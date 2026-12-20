# 现状审计与安全边界

基于 `d9cfda1` 的静态审阅，覆盖主模块目录、配置、CI/CD、数据库初始化资料、控制器/API 与移动端关键流程。业务能力以源码为证据，历史说明只作索引。实际部署、线上数据、运行、签名构建及依赖风险扫描留给 Luna 验证。以下优先级用于决定上线门槛。

## 系统怎么工作

```mermaid
flowchart LR
    Member["会员 App · Expo"] --> MemberApi["gymMaster · 8087"]
    WeChat["微信小程序 · 归档参考"] --> MemberApi
    Admin["管理员 · Vue 2"] --> AdminApi["管理后端 · 8080"]
    Admin -->|"部分运营页面直连"| MemberApi
    MemberApi --> MemberDb["默认 MySQL gymmaster"]
    MemberApi --> MemberRedis["Redis · 会员会话/缓存"]
    MemberApi --> External["邮件与文件/二维码"]
    AdminApi --> AdminDb["默认 MySQL ry-vue"]
    AdminApi --> AdminRedis["Redis · 管理会话"]
```

图中 Redis 表示两套逻辑用途，是否共用实例未知。数据库是仓库默认值，实际生产库和同步关系待核实。

| 模块 | 当前功能与证据 |
| --- | --- |
| [gymMaster](../../gymMaster/src/main/java/com/gymmaster) | Spring Boot 2.4.5、Java 17、MyBatis-Plus。会员登录、注册/找回密码、资料、会员等级、目标、账户。提供场馆与时段容量、课程/教练/公告/搜索、预约、账单、帖子/评论、媒体上传、二维码和健康探针。另含员工、教练、经理等管理路径。同一业务包中混有会员与管理操作。 |
| [管理后端](../../gym-management-system-master/src/main/java/com/gym/project) | Spring Boot 2.5.8、Java 17。RuoYi 风格的系统用户、角色、部门、菜单、岗位、字典、配置、日志/在线/任务/缓存监控和代码生成。健身业务含会员、VIP、使用记录、储物柜、学员分配、商品，以及 `com.gym.project.gymmaster` 中的预约、角色人员、公告、场馆、帖子和账单。Maven 入口是 `com.gym.GymApplication`；项目目录下另一份 `gymmaster/` 位于 Maven 常规源目录外，保留为历史参考，实际 Bean 与路由由 Luna 确认。 |
| [gym-ui](../../gym-ui/src) | Vue 2.6.12、Element UI、Vuex、Vue Router/Axios。提供登录、动态菜单、管理仪表盘，及会员、VIP/使用、储物柜、学员分配、商品，系统/监控/工具界面。通用请求代理默认指向管理后端 8080；部分场馆、课程、教练和预约页面经独立配置、直接向 8087 请求，需明确管理员凭证与服务端权限。仪表盘同时包含接口返回的数据与固定示例序列。 |
| [gym-mobile-app](../../gym-mobile-app/src) | Expo 56 / React Native 0.85、TypeScript、React Navigation、英/中/日。已具备首页、预约、社区、课程、个人中心五个入口，以及通知、搜索、视频、注册/重置、钱包、订单、签到和地址界面。签到与地址存于设备；预约有时段选择和本地草稿；完成度以接口联调为准。 |
| [GymMaster_wx](../../GymMaster_wx/app.json) | 历史会员端，直接连会员后端。保留内容和交互作为参考，本轮无需配置、重构或上架。 |
| [数据、测试与发布](../../.github/workflows/ci.yml) | `gymMaster/gymmaster.sql` 有快照和样例业务行；管理 SQL 目录只有说明，缺少可分发的 `ry-vue` 初始化脚本。现有 CI 分别构建/测试后端、Web 和移动端，并检查小程序语法。移动 CI 跑在 Ubuntu，单测可空跑；前端烟测可因浏览器缺失跳过。CD 将移动源码打 ZIP，管理包任务跳过 Boot repackage；需查验实际制品的启动方式。旧 PowerShell 脚本及已入 Git 的 Maven 工具目录属于历史启动方案。 |

Web 部分请求见 [预约页面](../../gym-ui/src/views/tool/reservation/index.vue#L149) 和 [课程页面](../../gym-ui/src/views/tool/course/index.vue#L142)。按契约差异处理管理预约新增调用，先查部署是否有兼容映射，源码中未找到它对应的控制器。

管理后端默认库见 [Druid 配置](../../gym-management-system-master/src/main/resources/application-druid.yml)，会员后端见 [应用配置](../../gymMaster/src/main/resources/application.yml)。分支 `origin/appmod/security-fix-20260625020355` 在本地基线中是 `master` 的祖先，无需把该分支当作独立升级来源。旧版 [开源优化计划](../../OPEN_SOURCE_OPTIMIZATION_PLAN.md) 与 [移动功能表](../../MOBILE_REWRITE_FEATURE_MAP.md) 保留历史背景。

## 优先审计结果

| ID / 门槛 | 静态证据 | Luna 的修复与验收 |
| --- | --- | --- |
| S1 · L1 | [会员安全配置](../../gymMaster/src/main/java/com/gymmaster/config/SecurityConfig.java#L47) 将整个 `/until/**` 列为公开；[同一控制器](../../gymMaster/src/main/java/com/gymmaster/controller/UntilController.java#L143) 同时包含课程更新。其余路径主要使用统一的认证要求；预约、账单和部分人员管理需按角色检查。 | 按方法与路由明示公开读接口，把写操作放进所需角色的服务。核实匿名、会员、员工及管理角色矩阵；新旧入口都采用相同权限边界。对 Web 直连会员服务的调用迁到明确的管理入口，避免暴露后台令牌给未授权的服务。管理端单独审核 [安全配置](../../gym-management-system-master/src/main/java/com/gym/framework/config/SecurityConfig.java#L95) 的文档页和 Druid 监控暴露。 |
| S2 · L1 | [账户](../../gymMaster/src/main/java/com/gymmaster/controller/AccountController.java#L34) 的增、改、删会接收金额或对象 ID；改删查询未按所有者限定。[结算](../../gymMaster/src/main/java/com/gymmaster/controller/BillController.java#L110) 以客户端商品价格计费、仅按账户 ID 取账户，并在多个步骤中依次写预约、账单与余额；该入口没有显式事务。[预约读取和更新](../../gymMaster/src/main/java/com/gymmaster/controller/ReservationController.java#L135) 也需补齐归属。 | 所有权由当前身份与数据层共同约束，金额以服务端价目和币种规则计算。停用演示充值路径的生产入口。用事务、唯一幂等约束与可原子占位的时段模型维护不变量；测试跨账号隔离、最后名额并发、重复请求只结算一次、中途失败无残留以及账单/余额对账。二维码交由提交后的任务生成。 |
| S3 · L1 | [验证码控制器](../../gymMaster/src/main/java/com/gymmaster/mail/CapController.java#L34) 把验证码作为响应数据返回，[移动注册](../../gym-mobile-app/src/screens/auth/RegisterScreen.tsx#L30) 在客户端比较，[服务端注册](../../gymMaster/src/main/java/com/gymmaster/controller/CustomerController.java#L100) 未验证验证码。[密码重置](../../gymMaster/src/main/java/com/gymmaster/controller/LoginController.java#L77) 生成令牌但发送仍是占位注释；客户端请求格式不同。 | 在服务端验证并一次性消费验证码，绑定用途、账户、过期时间，限制发送和验证频率；统一回复防止枚举，接开发邮件箱和正式邮件通道。重置后撤销旧会话。验证正常收件、过期、重复消费、频控和登录恢复。 |
| S4 · L1/L2 | [资料接口](../../gymMaster/src/main/java/com/gymmaster/controller/CustomerController.java#L127) 返回内部 `LoginUser`，[该对象](../../gymMaster/src/main/java/com/gymmaster/entity/LoginUser.java#L43) 含密码 getter，实际序列化字段待核验。会员会话经 JWT 和 Redis，[移动端](../../gym-mobile-app/src/utils/storage.ts#L6) 用 AsyncStorage 存 token，草稿与地址使用全局键。 | 改用最小响应 DTO，断言鉴权及个人资料序列化均无凭证或内部属性。统一通过 Spring Security 注入用户身份，分账户隔离本地草稿，迁移到 Keychain 并清理旧键，确认过期、登出、换号、重装行为。 |
| S5 · L0/L1 | 两套配置存在带默认值的敏感字段。Git 跟踪独立后端的 JKS 文件和含客户、员工、账户、预约行的数据库快照。文件是否包含有效材料及数据是否为合成，尚未验证。 | 私下确认资产来源、密钥有效性与数据授权。用环境注入和合成种子替代默认值，确认在用材料后撤销或轮换。处理公开历史前先确认发布与历史处理方案；记录依据，输出遮蔽后的结果。 |
| S6 · L1/L2 | [会员上传](../../gymMaster/src/main/java/com/gymmaster/controller/FileController.java#L119) 检查文件后缀，但存储帮助方法未校验解码后的内容；[预约二维码](../../gymMaster/src/main/java/com/gymmaster/controller/ReservationController.java#L167) 由对象字符串生成并写入静态路径。 | 以文件内容、尺寸、像素、资源归属与可见性为准；限制大小和频率，存储目录可部署。二维码用服务端可查验的短期不透明引用，审核图片元数据、静态公开范围和保留时间。 |
| S7 · L0/L4 | 依赖年代跨度大；Vue 2 与旧 Web 工具链仍在，移动发布只分发源码。数据库脚本、版本、构建产物与 GitHub Actions 权限未形成可验证的交付链。 | 固定工具链、锁文件与 Actions commit，最小化工作流权限。生成依赖与制品清单，检查秘密、镜像和依赖变化；支持风险例外到期和版本回滚。优先保证可重复构建。 |

权限属于服务与数据层：页面隐藏仅改善交互。用户身份、金额、容量、报价、余额、训练目标及文件可见性均由领域服务确认。后续 AI 入口只接公开目录或独立权限校验后的聚合数据，无法访问数据库表、会话库或支付写接口。密钥、个人资料和资金信息属于私人审计证据，合成数据用于工单、截图和评测。

## 领域归属与迁移

| 方案 | 代价与适用条件 |
| --- | --- |
| **先定边界，逐项归并（推荐）** | 会员入口、客户、预约和账单优先在 `gymMaster` 固化；管理服务保留员工身份、RBAC 和既有管理页面。用有权限的内部查询或只读投影给后台提供会员交易数据。先记录旧控制器和库的写入方，切换单项写入时冻结旧写入口，对账后逐步下线。两个系统的同步依旧需要监控。 |
| 在管理服务承接会员 API | 可复用管理 RBAC，但原有移动契约、会员会话和两个模型要一起迁移，回归面大。实际数据强依赖管理库且能提供可验证初始化/迁移时重新评估。 |
| 统一到单一新服务 | 长期部署简单；现阶段需要澄清数据、管理权限与生产使用，且同时面临版本升级和两端重写。留作领域边界清晰后的选择。 |

Luna 先画出 `customer/gym_member/sys_user` 和两个预约/账单模块的读写矩阵。每个写入口确定业务所有者，命名和字段冲突写入 ADR。数据迁移采用备份、演练、核对和可回滚读路径；资金或容量变更禁止依赖无对账的双写。
