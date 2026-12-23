# N0 和 N1A 交付说明

## 范围

N0 提供 Apple Silicon macOS 外置 SSD 上的隔离 MySQL、Redis、两套后端及 Web 验证。使用合成账号和业务数据。数据库、缓存、下载、日志与工具链均放在项目的 `.dev` 目录。测试不使用历史导出、外部 SMTP 或付费服务。N0 的管理库和会员库分别初始化。

N1A 将 Web 场馆、课程和预约入口迁至会员服务的受限运营接口。管理服务验证已有管理登录，按当前账号状态和角色菜单重新读取权限。会员服务通过固定的管理服务地址核验管理会话，并对每个操作执行权限检查。未配置管理地址时运营接口不可用。会员身份无法获得运营权限。

| 权限 | 范围 |
| --- | --- |
| `gym:venue:read:all` | 查看全部场馆 |
| `gym:venue:edit:all` | 修改场馆价格和描述 |
| `gym:course:read:all` | 查看课程与公开教练目录 |
| `gym:course:edit:all` | 创建、修改、删除课程 |
| `gym:reservation:read:all` | 查看预约与按 ID、场馆查询 |

通过管理端菜单权限为指定角色授予上述权限。内置超级管理员沿用现有全权限规则。带 `:all` 的授权覆盖所有场馆，应仅授予确需全局访问的人员。现有数据模型没有可信的场馆分配关系，其他权限一律拒绝。场馆级委派需要后续引入服务端授权表。

预约财务写入、封场和取消暂时关闭。N1B 统一容量及账务写入后再恢复。旧接口默认拒绝，会员自己的已审核读取和操作继续保留。公开教练目录使用展示字段。

## 配置与回滚

管理服务必须配置独立、随机的 `GYM_ADMIN_TOKEN_SECRET`，并为既有 Redis 配置 `GYM_REDIS_PASSWORD`。会员服务配置 `GYMMASTER_REDIS_PASSWORD`、原有 JWT 密钥和 `GYM_OPERATIONS_ADMIN_ACCESS_URL`。后者必须指向可信管理服务的 `/gym/operations/access`，生产使用 HTTPS。只允许本机回环地址使用 HTTP。Web 的 `VUE_APP_GYMMASTER_API` 必须指向可信会员服务源站，生产使用 HTTPS。限制 CORS 为实际管理端源站。密钥不得提交。

两个服务与 Web 应协调上线。出现问题时先停用运营入口，回退到上一套经验证的匹配版本。保留原会话与权限变更记录，核对是否需要撤销管理会话。恢复旧版本前应评估旧接口的访问限制。真实数据迁移和账务写入不在本批执行。

## 本地验证

先准备项目的 Java、Node 与依赖。Apple Silicon 上从仓库根目录执行以下命令。下载只使用公开工具，固定摘要校验。磁盘检查需要能够读取 macOS DiskManagement 信息。

```bash
bash scripts/bootstrap-dev.sh
bash scripts/n0-bootstrap-macos.sh
bash scripts/dev-exec.sh npm --prefix gym-ui ci --legacy-peer-deps --no-audit --no-fund
for project in gymMaster gym-management-system-master; do
  bash scripts/dev-exec.sh mvn -s scripts/maven-central-settings.xml -f "$project/pom.xml" -DskipTests package -B
done
bash scripts/n0-verify.sh
```

验证脚本创建独立数据目录，监听回环端口 13306、16379、18080、18087、18081。启动真实服务，验证登录、权限矩阵和 Web 页面后关闭本轮进程。使用本机 Chrome 执行无头浏览器检查。可用 `N0_SKIP_BROWSER=1` 仅运行 HTTP 验证，结果需注明未运行浏览器。管理端在本地使用 Spring 循环依赖兼容开关，避免旧 PageHelper 自动配置启动失败。

停止后保留 `.dev/n0` 以供检查，里面含随机测试凭据，权限限于当前用户。脚本拒绝覆盖既有状态。确认服务已停止后，可将该目录移到 SSD 上另一个私有目录，再运行全新验证。已有本轮 N0 状态时可用 `bash scripts/n0-verify.sh --existing`，该方式只关闭本次启动的应用，数据库和 Redis 由 `bash scripts/n0-services.sh stop` 停止。

手动检查可使用 `bash scripts/n0-services.sh status`。初始化由 `n0-services.sh start` 和 `n0-seed.sh` 完成。若初始化中断，先核实数据库目录和已创建的表。仅当合成表为空且管理库无表时才可使用 `n0-seed.sh --fixtures-only`。不要在其他数据库上运行测试种子。

## 数据归属

| 数据 | 会员服务 | 管理服务 |
| --- | --- | --- |
| 会员、钱包、账单 | 会员服务拥有并写入 | 独立管理库中的旧业务表仍需部署方核对 |
| 场馆、课程 | 运营接口经管理身份校验后写入会员库 | Web 经运营接口访问 |
| 预约、容量 | 移动预约事务写入会员库 | 旧管理服务仍有独立预约实现，实际部署连接关系待确认 |
| 管理用户、角色、菜单 | 只接收管理服务返回的当前权限 | 管理服务拥有并维护 |
| Redis 会话 | 会员服务使用独立逻辑库 3 | 管理服务使用逻辑库 0 |

N1B 需要统一所有容量和余额写入方，并验证封场与预约的竞争和回滚。部署前确认两套服务的数据库、Redis 隔离和旧管理业务入口。N1C 继续验证旧库迁移和恢复。微信小程序不在本批范围。
