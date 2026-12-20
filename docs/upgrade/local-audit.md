# 依赖与 GitHub Actions 审计

基线为 `d9cfda114edc18f99b794bb2c129d22e91da99e4`。本地审计日期为 2026-12-20，时区为 Asia/Shanghai。本文记录本次实际验证范围，后续漏洞数据库的结果可能变化。

## 工作区和环境

工作区位于外置 SSD 的 `/Volumes/KIOXIA_SSD/Personal_Project/GitHub_Projects/Gym_Product`。项目使用独立的 `.dev` 目录保存 Node 22.24.0、Zulu JDK 17、npm/Maven/Gradle 缓存、临时文件和审计原始报告。该目录已忽略。仓库自带 Maven 3.9.9。通过 `scripts/dev-exec.sh` 启动时，Java、Node 和上述缓存均指向项目目录。

macOS 的命令行工具仍由系统管理。完整 Xcode 未安装，Docker 守护进程未运行，默认 Docker 路径仍在系统盘。iOS 原生编译、模拟器及容器数据盘尚未完成外置配置和验证。此次未改动系统级安装或磁盘设置。

Apple Silicon macOS 可从项目根目录复现工具链。下载包使用固定 SHA-256 校验。

```bash
bash scripts/bootstrap-dev.sh
bash scripts/dev-exec.sh node --version
bash scripts/dev-exec.sh java -version
bash scripts/dev-exec.sh mvn -version
```

## 依赖审计结果

npm 数字按 npm audit 报告中的受影响包计数，包含传递依赖。生产列使用 `--omit=dev`，不代表漏洞已能在部署产物中利用。

| 项目 | 全量 critical / high / moderate / low | 生产 critical / high / moderate / low |
| --- | --- | --- |
| gym-ui | 16 / 37 / 96 / 16 | 4 / 4 / 6 / 5 |
| gym-mobile-app | 2 / 10 / 28 / 0 | 2 / 8 / 5 / 0 |

Web 原本缺少提交的 lockfile，现已生成并纳入版本控制。移动端对齐 Expo 检查要求的版本并更新 lockfile。移动端的 critical 包包括传递依赖 `cross-spawn` 和 `shell-quote`。Web 生产依赖中包含 `jade`、`jspdf` 及相关传递依赖的 critical 公告。需要继续核查实际打包路径和可达性，优先替换旧模板和 PDF 工具，再分批升级 Vue 构建链。不要直接执行 `npm audit fix --force`。

Maven 使用解析后的依赖坐标和 OSV 批量查询。可选的 `scripts/maven-central-settings.xml` 将项目声明的 `public` 镜像映射到 Maven Central。不同公告可能描述同一漏洞，以下为有公告的坐标版本数，不能与 npm 严重度直接比较。

| 项目 | 查询坐标版本 | 有公告 | 其中 compile / runtime / test |
| --- | ---: | ---: | --- |
| gymMaster | 154 | 45 | 39 / 2 / 4 |
| gym-management-system-master | 153 | 39 | 34 / 1 / 4 |

两个服务优先核查 Spring Web MVC、Jackson、Logback、Tomcat、SnakeYAML 和 Netty。先对照公告受影响条件及实际配置，再根据兼容性规划 Spring Boot 升级和回归测试。OSV 批量结果未完成逐条严重度或可利用性验证。原始报告保存在被忽略的 `.dev/reports`，避免提交体积较大的机器产物。

复查命令如下。npm audit 在发现公告时会返回非零退出码。

```bash
mkdir -p .dev/reports
bash scripts/dev-exec.sh npm --prefix gym-ui ci --legacy-peer-deps --no-audit --no-fund
bash scripts/dev-exec.sh npm --prefix gym-mobile-app ci --legacy-peer-deps --no-audit --no-fund
bash scripts/dev-exec.sh npm --prefix gym-ui audit
bash scripts/dev-exec.sh npm --prefix gym-mobile-app audit
for project in gymMaster gym-management-system-master; do
  bash scripts/dev-exec.sh mvn -s scripts/maven-central-settings.xml -B -f "$project/pom.xml" \
    org.apache.maven.plugins:maven-dependency-plugin:3.8.1:list \
    -DoutputFile="$PWD/.dev/reports/$project-dependencies.txt" -DappendOutput=false
  python3 scripts/audit-maven-osv.py ".dev/reports/$project-dependencies.txt" ".dev/reports/$project-osv.json"
done
```

## GitHub Actions 审计

CI 和 CD 的外部 action 改为完整提交 SHA，并在注释中保留对应版本。CI 默认只读，checkout 不持久化凭据，旧的同分支 CI 会被取消。CD 仅在 release job 授予 contents 写权限。Node 统一读取 `.nvmrc`，Web 安装使用 `npm ci`，移动端增加类型检查。Java 使用 17。工作流语法与 SHA 格式已在本地检查，GitHub 执行结果以 PR 中的检查为准。

## 本地验证与续跑

已通过移动端类型检查、Expo 依赖检查和 5 个 Jest 测试。Web 生产构建、i18n 检查、lint 和 20 个单元测试通过，lint 有 16 条警告。为减少本地安装时的脚本执行，依赖安装验证使用了 `--ignore-scripts`。CI 的正常生命周期、Playwright 烟测及 GitHub 托管运行仍需验证。

双后端依赖解析成功。后端测试进度及远端检查状态见 PR 的检查记录。若 GitHub 因额度无法启动作业，保留对应 run URL、状态及报错，待 2027-01-05 16:00（Asia/Shanghai）重新核查并重跑失败作业。仅重跑已有的失败作业，未创建的运行可从 PR 重新触发 CI。保留结果并更新 PR，未经授权不合并或发布。


## 后续本地修复

本节为 PR #1 的后续本地工作，尚未推送。PR 原始提交的 [CI 23](https://github.com/frankwyf/Gym_Product/actions/runs/50597326424) 六个作业通过，不能作为本节改动的远端验证。

- Web 移除无源码引用的 Jade，升级 jsPDF、Axios 和 js-cookie。jsPDF 改用命名导入，保留课程和场馆的 canvas 导出。参考 [jsPDF 发布记录](https://github.com/parallax/jsPDF/releases)。
- Web 构建链升级到 Vue CLI 5 和 Webpack 5，更新 SVG 插件及 Less loader。移除旧的 runtime 内联插件和 CI 的 OpenSSL legacy provider 设置，增加浏览器路径兼容，使用原生数组判断。Vue 2 和 Vue CLI 仍需后续迁移。参考 [Vue CLI 5 迁移说明](https://cli.vuejs.org/migrations/migrate-from-v4.html)。
- 修复会员和会员卡页面原有的损坏按钮标签，补充相应翻译。新增登录请求头和 PDF 导出浏览器烟测。
- 移动端通过 overrides 更新 cross-spawn 和 shell-quote。
- 开发脚本将 Expo 状态、Playwright 浏览器和 XDG 缓存指向项目 `.dev/cache`，禁用 Expo 遥测。独立 Expo 目录不继承系统已有的 Expo 登录状态。
- 两套后端升级至 Spring Boot 2.7.18 和 Spring Framework 5.3.39，更新 MySQL 驱动坐标。它们均已结束开源支持，只作为迁移过渡。后续仍需迁移到受支持的 Spring Boot 版本，核查 Jakarta、Spring Security 和依赖兼容性。参考 [Spring Boot 支持公告](https://spring.io/blog/2023/11/23/spring-boot-2-7-18-available-now/)。

### 修复后的审计

npm 数字仍为受影响包数量，生产列使用 `--omit=dev`。该分类包含构建工具的传递依赖，实际可达性需要单独核查。

| 项目 | 全量 critical / high / moderate / low | 生产 critical / high / moderate / low |
| --- | --- | --- |
| gym-ui | 4 / 16 / 51 / 8 | 0 / 0 / 6 / 4 |
| gym-mobile-app | 0 / 10 / 28 / 0 | 0 / 8 / 5 / 0 |

Web 剩余 critical 位于开发依赖中的 cross-spawn、lodash、tar 和 websocket-driver。优先跟踪上游构建工具修复，避免无验证的强制降级。移动端剩余 high 包含 Expo 和开发工具的传递依赖，需继续核查影响路径。

| Maven 项目 | 查询坐标版本 | 有公告 | 其中 compile / runtime / test |
| --- | ---: | ---: | --- |
| gymMaster | 155 | 39 | 34 / 2 / 3 |
| gym-management-system-master | 153 | 36 | 32 / 1 / 3 |

OSV 数量为坐标版本数，未去重到独立漏洞。Spring、Jackson、Logback、Tomcat 和 Netty 仍有公告。报告保存在 `.dev/reports/*-updated-osv.json`。

### 本地验证

- 两个前端均通过正常生命周期的 `npm ci`。Web 通过生产构建、i18n、lint 和 20 个单测，lint 有 9 条警告。移动端通过类型检查、Expo 依赖检查和 5 个单测。
- Web 通过 3 个浏览器烟测，覆盖登录页面、无旧令牌的登录请求和 PDF 导出。本地使用系统已有 Chrome 的隔离无头进程，浏览器用户目录位于 SSD。Playwright 自带浏览器下载未完成。另通过关闭 OpenSSL legacy provider 的生产构建、生产页面登录烟测和 GZIP 构建。生产页面测试拦截了所有外部请求。
- 两套后端均通过干净编译、单测和打包，分别为 4 个和 1 个单测。未启动连接 MySQL、Redis 的真实业务流程。

移动端已通过 Expo iOS JavaScript 导出，生成 971 个模块的 Hermes 包。CI 已增加该检查。此结果不包含原生编译、签名或模拟器验证。当前系统仅安装命令行工具，完整 Xcode 尚未配置。

### Redis 序列化复核

两个服务移除了 Fastjson 全局 AutoType 开关，分别使用独立的安全解析配置和精确类型名单。管理端同时移除了未使用的宽松 Jackson 类型配置。写入格式保持原有 Fastjson 类型标记。名单外的类型会被拒绝。

隔离环境中复现了原来的全局开关问题，并验证了修复后的会话、字典、普通值往返和恶意类型拒绝。会员服务 6 个测试、管理服务 3 个测试通过。测试使用合成数据，尚未连接真实 Redis 或验证线上旧缓存。发布前应核对缓存类型，采用独立命名空间或按范围清理旧缓存，并安排受影响用户重新登录。跨服务缓存隔离仍需联调确认。

### 发布安全

历史提交中跟踪的 `gymmaster.site.jks` 含私钥条目。当前版本停止跟踪该文件，Maven 打包同时排除常见私钥文件。历史提交仍可能公开可访问，须核实证书用途并轮换相关密钥。需要 TLS 时从部署环境挂载新的密钥库。
