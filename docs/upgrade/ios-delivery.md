# iOS 首发路线

继续用现有 Expo / React Native 工程交付 iPhone App。仓库已经有 `npm run ios`、iOS 权限声明和五个主 Tab；当前 `app.json` 缺正式 Bundle ID，发布工作流也未构建 iOS 二进制。SwiftUI 整体重写会复制现有的导航、状态、国际化和接口适配。遇到确实需要原生能力的功能时，先用 Expo 模块或配置插件，再评估单个 Swift 模块。

## 首发功能边界

| 能力 | 现状与工作量 | TestFlight 验收 |
| --- | --- | --- |
| 首页、目录、场馆/课程/公告 | 已有首页聚合、搜索、详情与视频入口。列表调用与实际路由需核对；视频现用 `expo-av`。 | 模拟器和 iPhone 均能浏览、搜索、打开详情；断网、空列表、过期链接有可恢复提示。视频保留时用匹配 SDK 的 `expo-video` 并验证真机播放。 |
| 登录、资料、注册、找回、账户删除 | 已有登录/注册/重置页面；后几项依赖 L1 契约。现有历史删除接口不等同于面向当前用户的完整账户删除流程。 | 登录恢复、退出、会话过期和切换账户；注册开放后验证收件、重置和在 App 内发起账户删除。 |
| 日期和时段、预约、我的订单 | 详情页读首日 `cap`；列表调用 `facility/getAllFacilities`，与独立后端现有路由表不匹配。草稿用从 0 开始的 UI 序号，缺日期与设施，后端按 1 到 8 识别正常时段。 | 复用已存在的设施读取能力；选日期与时段，下单、失败重试、刷新剩余量和读取自己的订单通过。用户看到的时段标签、时区、金额和状态与服务端一致。 |
| 付费、钱包、会员升级 | 账户增改删的 HTTP 方法和参数格式有差异。支付从客户端传商品和总价，L1 前不满足真实结算要求。 | 默认只用模拟结算或无需付费的预约；钱包和升级入口按开关控制，真实支付交给独立验收。 |
| 社区、签到与地址 | 发帖/评论/上传的参数与响应形状需联调；签到、地址是本地功能。 | 默认首批内测关闭公开发帖及评论；开放 UGC 前补举报、屏蔽、审核、联系入口与处理流程。地址与签到若进入首发，标示本机状态并验证换号、登出与保留规则。 |
| AI 助手 | 新功能，依赖 L3 的数据、权限与评估。 | 与 iOS 主流程独立开关，关闭后目录、预约与搜索照常可用。 |

## 接口收敛

从 [移动 API](../../gym-mobile-app/src/api/gymApi.ts) 与 [会员控制器](../../gymMaster/src/main/java/com/gymmaster/controller) 生成契约差异表，逐条写明 route、HTTP 方法、请求位置、鉴权、状态、响应 DTO、错误码和替代期。重点包括：

- 设施列表使用正确的公开读接口；新增日期与时段契约时明确场馆时区、营业日、容量及满位错误。选择项只传业务标识、数量与报价或请求 ID；价格、优惠、可用量均由服务端核算。
- 统一登录、邮件重置和会话错误。兼容期接收现有 `token` 与标准 Bearer 头，客户端以单一入口处理 401。过期必须明确提示，自动请求重试不重复扣款。
- Profile 改为只返回展示字段的 DTO。社区统一媒体 ID 与请求体；App 由客户端适配旧 `BackMsg` 到统一错误类型，页面只用标准化结果。
- 签约接口从小而稳定的会员 v1 契约开始。先手写薄 API 客户端；只有 OpenAPI 检查可避免契约漂移后才引入代码生成。

## 构建和安全

1. Luna 先按 [Expo SDK 56](https://docs.expo.dev/versions/v56.0.0/) 的配套版本和最低 Node 20.19.x 验证现有锁文件。选择实施时受支持且通过 npm、Expo 原生模块和 Android 回归的 Node LTS。只在平台支持或关键依赖需要时，单独开分支跨 SDK 升级。
2. 开发、测试、发布各有可辨识版本和 API 配置。正式构建明确要求 HTTPS 测试/生产域名，拒绝 localhost、默认内网地址及全局 ATS 豁免。`EXPO_PUBLIC_*` 适用于公开配置。
3. 使用 [Expo SecureStore](https://docs.expo.dev/versions/v56.0.0/sdk/securestore/) 把会话存到 iOS Keychain，明确旧 AsyncStorage token 的迁移或重新登录策略；只保留必要本地信息，处理错误状态与清理，确认 Keychain 跨重装的实际行为。
4. 优先通过本地 Xcode 与 Expo 开发构建验证，签名可选择 Xcode 本地归档或 [EAS iOS 构建、提交](https://docs.expo.dev/submit/ios/)。固定 Bundle ID、最低系统版本、使用的 Xcode、签名归属和构建来源。按 [Apple 当期上传要求](https://developer.apple.com/support/upcoming-requirements/) 核对 App Store Connect 接收的 Xcode/SDK。
5. 依首发功能选择权限。准备无网络、弱网、过期会话、低内存以及前后台切换的验证；验证 VoiceOver、动态字体、键盘和安全区、深浅色实际策略、触达区域与语言回退。若继续声明支持 iPad，补 iPad 验收，否则把首发设备范围在配置中明确。
6. 上架材料覆盖隐私政策、数据类型与用途、依赖隐私清单与 Required Reason API、支持联系和审核账号。提供注册时按 [Apple 账户删除要求](https://developer.apple.com/help/app-review/guideline-reference/5-1-1-account-deletion) 支持 App 内发起删除；开放社区按 [Apple 审核规则](https://developer.apple.com/app-store/review/guidelines/) §1.2 完成治理。到店消费与 App 内数字内容分别按 §3.1 核对支付类型，真实商用另行确定渠道和退款边界。用 [OWASP MASVS](https://mas.owasp.org/MASVS/) 做移动端验收索引。

## 交付回执

| 结果 | 需要保留的证据 |
| --- | --- |
| 模拟器通过 | 源提交、工具链和完整冒烟路径，含失败分支 |
| 真机开发构建通过 | 型号、系统版本、构建编号和权限/存储/网络验收 |
| TestFlight 可用 | App Store Connect 构建编号、处理结果、授权测试组与设备安装证据 |
| App Store 上架 | 单独提交审批和实际状态；另有已核实的隐私、支付、内容治理材料 |

测试环境与本地数据可安全重置。发布回退优先利用服务端关停开关和兼容旧版 API；原生依赖变更通过新构建替换和用户升级处理。
