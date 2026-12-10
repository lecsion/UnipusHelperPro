package org.unipus.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class FileUtils {
   public static void addStringAsZipEntry(ZipOutputStream zipOut, String entryName, String content) throws IOException {
      ZipEntry entry = new ZipEntry(entryName);
      zipOut.putNextEntry(entry);
      byte[] data = content.getBytes(StandardCharsets.UTF_8);
      zipOut.write(data);
      zipOut.closeEntry();
   }
}
