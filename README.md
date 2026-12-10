# Unipus Helper Pro

Unipus Helper Pro `1.0.3-webview2` 的可编译源码恢复版本。

## 恢复来源

原始项目目录 `C:\Users\ma\.cache\unipus-build` 当前只剩 JDK、Maven、浏览器缓存和截图，没有找到原始 `src` 或 `pom.xml`。本工程由以下已安装版本恢复：

- `C:\Users\ma\AppData\Local\UnipusHelperPro\engine\1.0.3-webview2\unipus-webapp.jar`
- JAR 内的原始 `pom.xml`、`web/`、`icon/`、`log4j2.xml`
- JAR 内 `org.unipus.*` 的 Java 25 字节码

Java 源码使用 Vineflower 1.11.1 反编译恢复。`LogPanel` 中一个表格取值方法由 CFR 0.152 交叉恢复。类名、方法签名、资源文件和主要控制流来自发布版本，但注释、局部变量名和原始代码格式无法保证与丢失的源文件逐字一致。

## 环境

- JDK 25
- Maven 3.9+
- Windows 10/11（桌面版使用 WebView2）

## 构建

```powershell
mvn clean package
```

产物：

- `target/unipusHelperPro-1.0.3-webview2.jar`
- `target/unipusHelperPro-1.0.3-webview2-webapp.jar`

`webapp` 版本包含全部依赖，可直接启动本地 Web 引擎：

```powershell
java -jar target/unipusHelperPro-1.0.3-webview2-webapp.jar --port=0
```

启动后控制台会输出 `UNIPUS_READY <端口> <访问令牌>`。桌面壳程序通过该端口和令牌访问本地服务。

## 工程结构

```text
src/main/java/org/unipus/
  unipus/       登录、课程、任务和学习逻辑
  web/          请求、Cookie 与 API 响应模型
  webui/        本地 HTTP 服务与 Web 会话
  ui/           旧 Swing 界面
  log/          日志采集与报告
src/main/resources/
  web/          WebView2 前端资源
  icon/         应用图标
  log4j2.xml    日志配置
```

## 说明

这是恢复工程，不包含发布包中的本地运行时、浏览器缓存、账号数据、日志或诊断报告。提交前请继续遵守仓库中的 `.gitignore`，不要把这些运行数据加入 Git。

本工具仅供学习与研究使用。
