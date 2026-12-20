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

双后端依赖解析成功。后端测试进度及远端检查状态见 PR 的检查记录。若 GitHub 因额度无法启动作业，保留对应 run URL、状态及报错，待 2027-01-01 16:00（Asia/Shanghai）重新核查并重跑失败作业。仅重跑已有的失败作业，未创建的运行可从 PR 重新触发 CI。保留结果并更新 PR，未经授权不合并或发布。
