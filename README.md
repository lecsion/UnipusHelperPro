# Unipus Helper Pro

**面向 U 校园课程的本地学习任务管理与自动化控制台。**

Unipus Helper Pro 将账号登录、课程选择、学习任务排队、进度监控和运行诊断整合到一个桌面界面中。业务逻辑由 Java 引擎执行，WebView2 提供轻量、现代的交互界面。账号信息和学习数据仅在本机与 U 校园服务之间传输。

> 本项目是独立维护的第三方工具，与 U 校园官方及其运营方无关联。使用前请确认符合所在学校的规定和平台服务条款。

![Unipus Helper Pro 界面预览](docs/screenshot.png)

*界面预览，图中为示例数据。*

## 项目定位

U 校园课程通常包含多个章节、资源节点和学习任务。频繁切换课程、确认进度和查看运行状态会产生大量重复操作。

Unipus Helper Pro 将这些流程集中到一个任务队列中：

- 一个界面管理多个学习任务。
- 后台持续执行课程学习流程。
- 随时查看任务状态、学习进度和运行日志。
- 出现异常时生成诊断报告，便于定位问题。

## 核心功能

### 学习任务管理

- 支持添加多个账号学习任务。
- 支持选择课程和课程资源。
- 支持启动、暂停、继续、停止和移除任务。
- 后台任务独立运行，界面关闭前可继续观察进度。

### 课程学习

- 按课程结构遍历必修知识点和学习节点。
- 支持课程要求检测、学习时长处理和任务状态同步。
- 自动维护登录状态、Cookie 和请求认证信息。
- 在学习过程中持续更新任务进度与当前状态。

### 实时监控

- 展示任务总数、运行中任务、已完成任务和总进度。
- 展示单个账号的课程、当前学习节点和百分比进度。
- 提供可搜索、按级别筛选的运行日志。
- 提供本地网络请求记录，便于排查接口和状态问题。

### 诊断与报告

- 支持生成包含运行状态的诊断报告。
- 支持查看请求、响应、Cookie 和异常信息。
- 日志与报告默认保存在本地运行目录，不进入源码仓库。

### 本地安全边界

- Java 引擎仅监听 `127.0.0.1`，不向局域网开放。
- 本地接口使用随机访问令牌鉴权。
- 前端与引擎通过 `X-Unipus-Token` 请求头通信。
- 账号密码不会写入项目源码或 Git 仓库。

## 界面预览

主界面包含四个区域：

1. **任务概览**：任务总数、运行中数量、完成数量和总体进度。
2. **任务队列**：每个账号任务的状态、课程信息和操作入口。
3. **运行日志**：实时日志、级别过滤和关键字搜索。
4. **网络诊断**：请求状态、耗时、请求头和响应信息。

界面支持浅色和深色主题，并针对桌面分辨率进行了布局适配。

## 技术栈

| 模块 | 技术 |
| --- | --- |
| 运行环境 | Java 25 |
| 构建工具 | Maven 3.9+ |
| 本地服务 | Java `HttpServer` |
| HTTP 客户端 | OkHttp |
| JSON | Gson |
| 日志 | Log4j2 |
| 认证与加密 | JJWT、AES-GCM、PBKDF2 |
| 桌面界面 | WebView2 + HTML/CSS/JavaScript |
| 旧版界面 | Java Swing + FlatLaf |
| HTML 解析 | Jsoup |

## 环境要求

- Windows 10 或 Windows 11
- JDK 25
- Maven 3.9 或更高版本
- Microsoft Edge WebView2 Runtime

## 构建项目

```powershell
mvn clean package
```

构建完成后会生成：

```text
target/
  unipusHelperPro-1.0.3-webview2.jar
  unipusHelperPro-1.0.3-webview2-webapp.jar
```

其中 `webapp` 文件包含全部运行依赖，可以直接启动。

## 启动 Java 引擎

```powershell
java -jar target/unipusHelperPro-1.0.3-webview2-webapp.jar --port=0
```

启动成功后控制台会输出：

```text
UNIPUS_READY <port> <token>
```

桌面宿主程序会读取端口和访问令牌，并加载本地界面。

也可以在浏览器中直接访问：

```text
http://127.0.0.1:<port>/?token=<token>
```

### 可选启动参数

| 参数 | 说明 |
| --- | --- |
| `--port=<port>` | 指定监听端口，`0` 表示自动分配 |
| `--token=<token>` | 指定本地接口访问令牌 |
| `--app-dir=<path>` | 指定运行数据目录 |

## 使用流程

1. 启动 Unipus Helper Pro。
2. 点击“添加账号”，填写账号和密码。
3. 登录成功后选择课程和课程资源。
4. 将任务加入队列并开始学习。
5. 在主界面查看当前节点和学习进度。
6. 出现异常时打开运行日志或生成诊断报告。

## 工程结构

```text
src/main/java/org/unipus/
  unipus/       登录、课程、任务和学习流程
  web/          HTTP 请求、Cookie 与 API 响应模型
  webui/        本地 HTTP 服务与 Web 会话
  ui/           桌面 Swing 界面组件
  log/          日志采集与报告
  util/         JSON、加密、文件和 Web 工具

src/main/resources/
  web/          WebView2 前端页面、样式和脚本
  icon/         应用图标
  log4j2.xml    日志配置
```

## 数据与安全

本仓库只包含程序源码和界面资源，不包含：

- 账号密码或登录令牌
- 浏览器用户数据
- Cookie 持久化文件
- 运行日志和诊断报告
- 本地数据库与缓存

实际运行时产生的文件由 `.gitignore` 排除。网络诊断信息可能包含请求参数和 Cookie，分享日志或诊断报告前应自行检查并脱敏。

## 开发说明

### 本地编译

```powershell
$env:JAVA_HOME = "<JDK 25 安装目录>"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn clean package
```

### 主要入口

- Web 引擎入口：`org.unipus.webui.WebMain`
- 桌面入口：`org.unipus.Main`
- 本地 HTTP 服务：`org.unipus.webui.WebServer`
- Web 会话与任务桥接：`org.unipus.webui.WebSession`

## 项目状态

当前版本为 `1.0.3-webview2`。

- Java 引擎和前端资源可独立构建。
- Web 服务启动、页面加载、令牌鉴权和正常退出流程已验证。
- 项目目前没有自动化测试，提交代码修改前请至少执行一次完整构建和启动冒烟测试。

## 问题反馈

提交问题时建议附上：

- 操作系统版本
- 程序版本
- 触发问题的操作步骤
- 界面截图或录屏
- 脱敏后的运行日志

请勿在公开 Issue 中提交账号密码、完整 Cookie、访问令牌或其他敏感信息。

## 版权与许可

本项目暂未声明开源许可证。公开发布、分发或商用前，请确认代码、名称、图标及其他资源的授权范围。

---

**Unipus Helper Pro**
让课程任务管理更清晰，让运行状态和问题定位更直接。
