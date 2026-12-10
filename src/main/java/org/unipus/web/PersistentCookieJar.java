package org.unipus.web;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.Closeable;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;
import okhttp3.Cookie.Builder;
import org.jetbrains.annotations.NotNull;

public final class PersistentCookieJar implements CookieJar, Closeable {
   private final ConcurrentMap<String, CopyOnWriteArrayList<Cookie>> store = new ConcurrentHashMap<>();
   private final ScheduledExecutorService cleaner;
   private final File persistenceFile;
   private final SecretKey encryptionKey;
   private final Gson gson = new Gson();
   private final long saveDebounceMillis = 1000L;
   private volatile long lastSaveRequestedAt = 0L;
   private final Object persistLock = new Object();
   private static final SecureRandom RANDOM = new SecureRandom();
   private static final int GCM_IV_LEN = 12;
   private static final int SALT_LEN = 16;
   private static final int GCM_TAG_LEN_BITS = 128;

   public PersistentCookieJar(File persistenceFile, SecretKey encryptionKey, long cleanupIntervalSeconds) throws IOException {
      this.persistenceFile = persistenceFile;
      this.encryptionKey = encryptionKey;
      if (cleanupIntervalSeconds > 0L) {
         this.cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "cookie-jar-cleaner");
            t.setDaemon(true);
            return t;
         });
         this.cleaner.scheduleAtFixedRate(this::cleanupExpired, cleanupIntervalSeconds, cleanupIntervalSeconds, TimeUnit.SECONDS);
      } else {
         this.cleaner = null;
      }

      if (this.persistenceFile != null && this.encryptionKey != null && this.persistenceFile.exists()) {
         try {
            for (PersistentCookieJar.CookieSerializable cs : readFromFile(this.persistenceFile, this.encryptionKey)) {
               Cookie c = cs.toCookie();
               if (c.expiresAt() > System.currentTimeMillis()) {
                  this.addToStore(c);
               }
            }
         } catch (Exception var9) {
            throw new IOException("Failed to load persisted cookies", var9);
         }
      }
   }

   @Override
   public void saveFromResponse(@NotNull HttpUrl url, List<Cookie> cookies) {
      boolean changed = false;
      long now = System.currentTimeMillis();

      for (Cookie c : cookies) {
         if (c.expiresAt() <= now) {
            changed |= this.removeFromStore(c);
         } else {
            changed |= this.addToStore(c);
         }
      }

      if (changed) {
         this.scheduleSave();
      }
   }

   @NotNull
   @Override
   public List<Cookie> loadForRequest(HttpUrl url) {
      List<Cookie> result = new ArrayList<>();
      long now = System.currentTimeMillis();
      String host = url.host();
      String path = url.encodedPath();
      boolean isHttps = url.isHttps();

      for (Entry<String, CopyOnWriteArrayList<Cookie>> entry : this.store.entrySet()) {
         for (Cookie c : entry.getValue()) {
            if (c.expiresAt() <= now) {
               this.removeFromStore(c);
            } else if (domainMatches(host, c.domain()) && pathMatches(path, c.path()) && (!c.secure() || isHttps)) {
               result.add(c);
            }
         }
      }

      result.sort((a, b) -> Integer.compare(b.path().length(), a.path().length()));
      return result;
   }

   public List<Cookie> getAllCookies() {
      return this.store.values().stream().flatMap(Collection::stream).filter(c -> c.expiresAt() > System.currentTimeMillis()).collect(Collectors.toList());
   }

   public List<Cookie> getCookiesForUrl(HttpUrl url) {
      return this.loadForRequest(url);
   }

   public boolean addCookie(Cookie cookie) {
      boolean changed = this.addToStore(cookie);
      if (changed) {
         this.scheduleSave();
      }

      return changed;
   }

   public boolean removeCookie(Cookie cookie) {
      boolean removed = this.removeFromStore(cookie);
      if (removed) {
         this.scheduleSave();
      }

      return removed;
   }

   public void clear() {
      boolean had = !this.store.isEmpty();
      this.store.clear();
      if (had) {
         this.scheduleSave();
      }
   }

   public void saveNow() throws IOException {
      if (this.persistenceFile != null && this.encryptionKey != null) {
         synchronized (this.persistLock) {
            List<PersistentCookieJar.CookieSerializable> list = this.collectSerializableList();
            writeToFile(this.persistenceFile, this.encryptionKey, list);
            this.lastSaveRequestedAt = System.currentTimeMillis();
         }
      }
   }

   @Override
   public void close() {
      if (this.cleaner != null) {
         this.cleaner.shutdown();

         try {
            this.cleaner.awaitTermination(2L, TimeUnit.SECONDS);
         } catch (InterruptedException var3) {
            Thread.currentThread().interrupt();
         }
      }

      try {
         this.saveNow();
      } catch (IOException var2) {
      }
   }

   private boolean addToStore(Cookie c) {
      String domainKey = normalizeDomainKey(c.domain());
      CopyOnWriteArrayList<Cookie> list = this.store.computeIfAbsent(domainKey, d -> new CopyOnWriteArrayList<>());
      String key = cookieIdentityKey(c);

      for (int i = 0; i < list.size(); i++) {
         Cookie existing = list.get(i);
         if (cookieIdentityKey(existing).equals(key)) {
            if (!existing.equals(c)) {
               list.set(i, c);
               return true;
            }

            return false;
         }
      }

      list.add(c);
      return true;
   }

   private boolean removeFromStore(Cookie c) {
      String domainKey = normalizeDomainKey(c.domain());
      CopyOnWriteArrayList<Cookie> list = this.store.get(domainKey);
      if (list == null) {
         return false;
      } else {
         boolean removed = list.removeIf(existing -> cookieIdentityKey(existing).equals(cookieIdentityKey(c)));
         if (list.isEmpty()) {
            this.store.remove(domainKey, list);
         }

         return removed;
      }
   }

   private void cleanupExpired() {
      long now = System.currentTimeMillis();
      boolean changed = false;

      for (Entry<String, CopyOnWriteArrayList<Cookie>> entry : this.store.entrySet()) {
         CopyOnWriteArrayList<Cookie> list = entry.getValue();
         boolean localChanged = list.removeIf(c -> c.expiresAt() <= now);
         if (localChanged) {
            changed = true;
         }

         if (list.isEmpty()) {
            this.store.remove(entry.getKey(), list);
         }
      }

      if (changed) {
         try {
            this.saveNow();
         } catch (IOException var8) {
         }
      }
   }

   private void scheduleSave() {
      if (this.persistenceFile != null && this.encryptionKey != null) {
         this.lastSaveRequestedAt = System.currentTimeMillis();
         Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "cookie-save-trigger");
            t.setDaemon(true);
            return t;
         }).schedule(() -> {
            long delta = System.currentTimeMillis() - this.lastSaveRequestedAt;
            if (delta >= 1000L) {
               try {
                  this.saveNow();
               } catch (IOException var4) {
               }
            }
         }, 1000L, TimeUnit.MILLISECONDS);
      }
   }

   private List<PersistentCookieJar.CookieSerializable> collectSerializableList() {
      long now = System.currentTimeMillis();
      List<PersistentCookieJar.CookieSerializable> out = new ArrayList<>();

      for (Cookie c : this.getAllCookies()) {
         if (c.expiresAt() > now) {
            out.add(new PersistentCookieJar.CookieSerializable(c));
         }
      }

      return out;
   }

   private static void writeToFile(File f, SecretKey key, List<PersistentCookieJar.CookieSerializable> list) throws IOException {
      byte[] plaintext = new Gson().toJson(list).getBytes(StandardCharsets.UTF_8);
      byte[] salt = new byte[16];
      RANDOM.nextBytes(salt);
      byte[] iv = new byte[12];
      RANDOM.nextBytes(iv);

      try {
         byte[] ciphertext = aesGcmEncrypt(key, iv, plaintext);

         try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(salt);
            fos.write(iv);
            fos.write(ciphertext);
         }

         try {
            f.setReadable(false, false);
            f.setReadable(true, true);
            f.setWritable(false, false);
            f.setWritable(true, true);
         } catch (Exception var11) {
         }
      } catch (Exception var13) {
         throw new IOException("Failed to encrypt and write cookie file", var13);
      }
   }

   private static List<PersistentCookieJar.CookieSerializable> readFromFile(File f, SecretKey key) throws IOException {
      byte[] all = Files.readAllBytes(f.toPath());
      if (all.length < 29) {
         return Collections.emptyList();
      } else {
         byte[] salt = Arrays.copyOfRange(all, 0, 16);
         byte[] iv = Arrays.copyOfRange(all, 16, 28);
         byte[] ciphertext = Arrays.copyOfRange(all, 28, all.length);

         try {
            byte[] plaintext = aesGcmDecrypt(key, iv, ciphertext);
            String json = new String(plaintext, StandardCharsets.UTF_8);
            Type listType = (new TypeToken<List<PersistentCookieJar.CookieSerializable>>() {}).getType();
            List<PersistentCookieJar.CookieSerializable> list = new Gson().fromJson(json, listType);
            return list == null ? Collections.emptyList() : list;
         } catch (Exception var10) {
            throw new IOException("Failed to decrypt/read cookie file", var10);
         }
      }
   }

   private static byte[] aesGcmEncrypt(SecretKey key, byte[] iv, byte[] plaintext) throws Exception {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      GCMParameterSpec spec = new GCMParameterSpec(128, iv);
      cipher.init(1, key, spec);
      return cipher.doFinal(plaintext);
   }

   private static byte[] aesGcmDecrypt(SecretKey key, byte[] iv, byte[] ciphertext) throws Exception {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      GCMParameterSpec spec = new GCMParameterSpec(128, iv);
      cipher.init(2, key, spec);
      return cipher.doFinal(ciphertext);
   }

   private static String normalizeDomainKey(String domain) {
      if (domain == null) {
         return "";
      } else {
         return domain.startsWith(".") ? domain.substring(1) : domain;
      }
   }

   private static boolean domainMatches(String host, String cookieDomain) {
      if (cookieDomain == null) {
         return false;
      } else {
         String cd = normalizeDomainKey(cookieDomain).toLowerCase(Locale.ROOT);
         String h = host.toLowerCase(Locale.ROOT);
         return h.equals(cd) ? true : h.endsWith("." + cd);
      }
   }

   private static boolean pathMatches(String requestPath, String cookiePath) {
      if (cookiePath != null && !cookiePath.isEmpty()) {
         if (requestPath == null) {
            requestPath = "/";
         }

         if (!requestPath.startsWith("/")) {
            requestPath = "/" + requestPath;
         }

         if (!cookiePath.startsWith("/")) {
            cookiePath = "/" + cookiePath;
         }

         return requestPath.startsWith(cookiePath);
      } else {
         return true;
      }
   }

   private static String cookieIdentityKey(Cookie c) {
      return c.name() + "|" + normalizeDomainKey(c.domain()) + "|" + c.path();
   }

   public static SecretKey deriveKeyFromPassword(char[] password, byte[] salt, int iterations, int keyBits) throws Exception {
      PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyBits);
      SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
      byte[] keyBytes = f.generateSecret(spec).getEncoded();
      return new SecretKeySpec(keyBytes, "AES");
   }

   private static final class CookieSerializable {
      String name;
      String value;
      String domain;
      String path;
      long expiresAt;
      boolean secure;
      boolean httpOnly;

      CookieSerializable() {
      }

      CookieSerializable(Cookie c) {
         this.name = c.name();
         this.value = c.value();
         this.domain = c.domain();
         this.path = c.path();
         this.expiresAt = c.expiresAt();
         this.secure = c.secure();
         this.httpOnly = c.httpOnly();
      }

      Cookie toCookie() {
         Builder b = new Builder().name(this.name).value(this.value).path(this.path == null ? "/" : this.path).expiresAt(this.expiresAt);
         b.domain(this.domain);
         if (this.secure) {
            b.secure();
         }

         if (this.httpOnly) {
            b.httpOnly();
         }

         return b.build();
      }
   }
}
