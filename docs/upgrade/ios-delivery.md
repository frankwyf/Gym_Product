# iOS 交付与验收

## 实现范围

现有 Expo / React Native 工程提供 iPhone 界面，保留首页、场馆、课程、公告、视频、搜索和会员资料。注册与重置使用邮件验证码，登录会话存入设备 Keychain。预约选择上海时区的日期与时段，服务端核价、锁定场馆与钱包、校验容量，事务内写入预约与账单。重复请求使用同一请求 ID，弱网后可恢复未确认的预约。钱包仅展示现有余额，预约从余额扣款。暂未接入充值、会员购买或外部支付。

社区仅提供文字帖子。新帖进入待审核队列，获批后才向其他会员展示。会员可举报、屏蔽作者和解除屏蔽。旧社区数据不会自动获得批准。签到和地址仅保存在本机，不能作为门禁或配送凭证。AI 功能的路线与数据边界见 [AI 产品计划](ai-product-plan.md)，本次未接入模型服务。

## 配置与数据库

1. 在独立测试库验证备份和恢复。审查 [迁移脚本](../../gymMaster/migrations/20261220_mobile_booking.sql) 开头的重名、重复邮箱查询，处理冲突后再执行。脚本增加预约幂等记录、删除申请和社区治理表，并调整帖子内容字符集。DDL 可能锁表，需安排维护窗口。脚本尚未应用到生产数据库。
2. 设置 `GYMMASTER_JWT_KEY`、数据库、Redis、SMTP 和允许的 Web 来源。JWT 密钥应为至少 32 字节的随机密钥经 Base64 编码。邮件服务器需要可用的发件账号。后端仅通过 HTTPS 反向代理提供给设备。
3. 设置 `APP_ENV=production` 和 `EXPO_PUBLIC_API_URL=https://api.example.com/`。生产配置会拒绝 IP、内网主机名、HTTP 和带凭据的 URL。域名解析、证书和访问权限仍需单独验证。
4. 旧客户端的注册、验证码、钱包修改、支付和预约写入接口已停用。先协调 Web 和微信端迁移。旧会话需要重新登录。管理权限目前没有接入员工角色，受保护的管理写接口需要补齐角色系统后才能恢复。旧公开读接口仍需单独完成访问控制审计。

## 审核与删除

管理员在 `mobile_post_review` 审核待审内容，更新为 `approved` 或 `rejected`。定期检查 `mobile_content_report`，必要时撤下内容并处理投诉。运营团队需提供可联系的支持渠道和内容政策。现有客户端不会自动审核旧帖。

账户删除需要用户在个人页重新输入密码并确认。服务端记录到 `mobile_account_deletion_request` 并撤销当前会话。运营人员须及时核实并完成删除或依法保留必要账单，记录处理状态并通知用户。当前没有自动删除或通知系统，正式开放前需确认保留政策、建立处理人员与时限，并验证完整删除流程。用户在运营处理前仍可重新登录。

## 验证

- 在 `gym-mobile-app` 执行 `npm ci --legacy-peer-deps`、`npm run typecheck`、`npm test -- --runInBand`、`npm run check:deps` 和 `npm run ios:bundle`。
- 后端执行 `mvn -f gymMaster/pom.xml test`。GitHub 的 Mobile integration 工作流使用独立 MySQL、Redis 和合成数据，覆盖注册、重置、会话撤销、并发抢位、重复请求、钱包归属及社区治理。测试不会读取原始 SQL 数据导出。
- iOS native verification 在标准 macOS runner 上生成原生项目并执行未签名模拟器编译。需要 Xcode 26.4 或更新版本。通过编译后仍需模拟器交互和真实设备验收。
- 本地有完整 Xcode 时可在移动工程目录执行 `npx expo prebuild --platform ios`、`npx expo run:ios`。生成的原生目录不提交。
- 版本标签触发 iOS simulator release 工作流，向 GitHub Release 附加可在模拟器安装的 ZIP。设置仓库变量 `IOS_RELEASE_API_URL` 可使用 HTTPS 服务地址。未设置时使用模拟器本机的 `http://localhost:8087/`。该压缩包仅适用于模拟器。

## 签名与发布

Bundle ID 暂定为 `com.frankwyf.gymproduct`，正式提交前需确认归属与可用性。TestFlight 需要 Apple Developer Program 团队、签名证书、描述文件和 App Store Connect 应用记录。当前工作区没有可用签名身份或完整 Xcode。未购买会员、上传构建或创建付费服务。

由有权限的团队选择本地 Xcode 归档，或使用已经授权且费用可控的构建渠道。提交前准备隐私政策、数据收集声明、支持网址、审核账号、截图和账户删除处理流程。测试真实邮件、HTTPS、弱网恢复、登出换号、VoiceOver 与真机播放。应用商店审核和 TestFlight 发布需要独立验证实际状态。

参考 [Expo iOS 提交](https://docs.expo.dev/submit/ios/)、[Apple 账户删除要求](https://developer.apple.com/help/app-store-connect/manage-submissions-to-app-review/overview-of-submitting-for-review/)、[Apple 审核规则](https://developer.apple.com/app-store/review/guidelines/)。
