# 开源调研与采用决策

调研日期 2026-12-20。核对 GitHub 项目、许可元数据、部分发布记录和上游文档。版本用于说明观察时点；实施时以正式兼容矩阵、发行状态和实际构建为准。仓库许可、模型权重许可、云服务条款是各自独立的决策。

## 产品和 iOS

| 项目与依据 | 适用场景与决定 |
| --- | --- |
| [expo/expo](https://github.com/expo/expo) · MIT；[现有 SDK 56 矩阵](https://docs.expo.dev/versions/v56.0.0/)；[发布记录](https://github.com/expo/expo/releases) | **采用现有栈**。现仓库已经用 Expo 56 / RN 0.85。以现有主版本验证 iOS，补 SecureStore、视频迁移、签名与构建；根据原生模块回归决定升级时点。 |
| [mobile-dev-inc/Maestro](https://github.com/mobile-dev-inc/Maestro) · Apache-2.0；[iOS 文档](https://github.com/mobile-dev-inc/maestro-docs/blob/main/introduction/get-started/supported-platform/ios/README.md) | **候选**。iOS 模拟器的登录、预约和登出冒烟。先把手工验收跑顺，原生权限和签名仍需真机验收。 |
| [LibreBooking/librebooking](https://github.com/LibreBooking/librebooking) · GPL-3.0 | **流程参考**。查看资源排期、可预约时段和限制如何组织。保留现有业务服务，与 Gym Product 的会员、账单、权限映射自行设计。 |
| [wger-project/wger](https://github.com/wger-project/wger) · AGPL-3.0；[2.7 发布](https://github.com/wger-project/wger/releases/tag/2.7) | **产品参考**。运动条目组织、训练记录及 API 的设计可作为后续训练摘要的参考。代码、素材和数据复用需要分别核对许可，首期没有此依赖。 |
| [OpenAPITools/openapi-generator](https://github.com/OpenAPITools/openapi-generator) · Apache-2.0 | **候选**。生成 TypeScript 类型或客户端。先验证生成件与 React Native、现有响应包兼容，合约稳定前使用薄适配器。 |

## AI 实现

| 项目与依据 | 适用场景与决定 |
| --- | --- |
| [openai/openai-java](https://github.com/openai/openai-java) · Apache-2.0；[v5.10.0](https://github.com/openai/openai-java/releases/tag/v5.10.0) | **单提供商候选**。正式选择该服务时，使用官方 SDK 接在服务端薄适配器后。先验证 Java 17 与现有 Jackson/HTTP 客户端依赖图，冲突无法隔离时使用独立小服务。 |
| [langchain4j/langchain4j](https://github.com/langchain4j/langchain4j) · Apache-2.0；[1.25.0](https://github.com/langchain4j/langchain4j/releases/tag/1.25.0) | **多提供商备选**。首版若确需并行对比本地与托管模型，可在 Java 模块实验基础库。检查依赖冲突与结构化输出；不要同时引入两个 AI 框架。 |
| [spring-projects/spring-ai](https://github.com/spring-projects/spring-ai) · Apache-2.0；[v2.1.1](https://github.com/spring-projects/spring-ai/releases/tag/v2.1.1)；[官方兼容矩阵](https://docs.spring.io/spring-ai/reference/get-started/project-setup.html) | **框架迁移后候选**。当时的 2.1.x 官方要求 Java 17+ 和 Spring Boot 4.2.x，现有 2.4.5/2.5.8 无法直接接入这条线。先完成业务部署基线；单一问答与周报可用薄适配器交付。 |
| [ollama/ollama](https://github.com/ollama/ollama) · MIT | **可选离线实验**。用合成数据评估多语言和成本。记录模型权重许可证、内存和真机以外的服务延迟；是否自管推理取决于效果、部署和维护成本。 |
| [promptfoo/promptfoo](https://github.com/promptfoo/promptfoo) · MIT；[0.128.0](https://github.com/promptfoo/promptfoo/releases/tag/0.128.0) | **采用其离线评测能力**。使用已审阅的评测配置、合成数据和固定版本做结构、来源、范围与降级回归。本地无模型模式跑固定响应和校验，获准的模型环境再跑完整质量评估。 |
| [OpenTelemetry Java Instrumentation](https://github.com/open-telemetry/opentelemetry-java-instrumentation) · Apache-2.0；[支持库列表](https://github.com/open-telemetry/opentelemetry-java-instrumentation/blob/main/docs/supported-libraries.md) | **先计数再扩展**。为延迟、错误、模型版本和成本建立最小观测；服务增多后接统一追踪。图表与日志默认排除模型正文。 |

AI 工程重点是评测、来源、可复核的指标和可关闭的集成。对本项目，公开目录检索与聚合指标已经能覆盖首发；向量数据库、自动决策和 MCP 工具接入放在明确测得收益后再评估。

## 应用安全与供应链

| 项目与依据 | 适用场景与决定 |
| --- | --- |
| [OWASP ASVS](https://github.com/OWASP/ASVS) · CC BY-SA 4.0；[OWASP MASVS](https://github.com/OWASP/masvs) · CC BY-SA 4.0；[OWASP GenAI Top 10](https://genai.owasp.org/llm-top-10/) | **采用做验收索引**。ASVS 对应服务鉴权、会话、输入和敏感信息；MASVS 对应 iOS 存储、网络、权限和隐私；GenAI 指引对应知识源、模型权限、输出和用量。按本项目选适用条款记录证据。 |
| [Gitleaks](https://github.com/gitleaks/gitleaks) · MIT | **采用 CLI**。对提交和历史生成遮蔽后的秘密扫描结果。JKS、SQL 导出和样例数据另做明确的资产盘点；对照实际来源和有效性后关闭问题。 |
| [Trivy](https://github.com/aquasecurity/trivy) · Apache-2.0；[CycloneDX Maven plugin](https://github.com/CycloneDX/cyclonedx-maven-plugin) · Apache-2.0 | **采用**。分别生成 Maven 依赖清单与扫描锁文件、发布制品或镜像。报告注明扫描器、漏洞库日期及覆盖范围；确认的修复风险进入版本门槛，例外注明责任人与到期时间。 |
| [OpenSSF Scorecard](https://github.com/ossf/scorecard) · Apache-2.0；[GitHub 构建证明](https://docs.github.com/en/actions/concepts/security/artifact-attestations) | **采用供应链实践**。查关键 Actions 引用、分支保护和工作流权限，逐步绑定经验证的 release 制品、来源提交和 SBOM。仓库启用取决于项目设置和发布渠道。 |
| [Testcontainers for Java](https://github.com/testcontainers/testcontainers-java) · MIT | **采用到关键集成测试**。以隔离 MySQL/Redis 校验协议、事务、并发与回滚；本机和 CI 预先确认兼容的容器运行时。 |
| [Spring Security](https://github.com/spring-projects/spring-security) · Apache-2.0；[Spring Boot 迁移指南](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide)；[OpenRewrite](https://github.com/openrewrite/rewrite) · Apache-2.0 | **升级现有框架**。先收紧业务权限和会话边界，迁移时按服务处理 `javax`/Jakarta、Security DSL、Springfox、MyBatis 和序列化。代码迁移工具的输出按人审和契约测试验收。目标版本查 [Spring 支持信息](https://spring.io/projects/spring-boot#support)。 |
| [Vue 2](https://github.com/vuejs/vue)；[Node.js 官方发布节奏](https://github.com/nodejs/Release#release-schedule) | **先稳定再替换**。旧 Web 工具链用固定版本形成基线，优先更新高风险依赖；后续按登录、权限菜单、核心页面逐步迁 Vue 3/Vite。适配目标 Node LTS 需同时验证 Vue 和 Expo，允许单独版本。 |

落地时每个引入项记录目的、固定版本、许可证、维护方、目标环境、依赖风险、弃用路径及验收证据。更新一次只跨一个明确边界；优先支持版、构建重复性和可审计依赖。
