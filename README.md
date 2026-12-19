# StylePulse · 服装返单决策系统

基于 Java 17、Spring Boot 3、MyBatis-Plus、H2 和 Redis 7 的全栈演示项目。Vue 3 + TypeScript 工作台使用 Pinia、Vue Router、Axios、ECharts 和 Vite。浏览器只访问同源的 `/api`，由 Spring Boot 一并提供生产构建的静态页面和业务接口。

![演示环境运营总览](docs/assets/workbench.png)

## 启动演示

**从 GitHub 克隆源码的用户请先构建。** 仓库不跟踪构建产物。先按下文「构建」完成前端及 Maven 打包，可直接运行生成的 JAR。若使用下方 Docker Compose 或 Windows 启动脚本，请先在项目根目录新建 `release` 文件夹，将 `stylepulse-start/target/stylepulse-start-1.0.0-SNAPSHOT.jar` 复制为 `release/stylepulse.jar`。已包含该文件的演示压缩包可直接启动。

**方式一，使用 Docker Desktop 或 Docker Compose v2。** 解压完整项目，进入包含 `compose.yaml` 的目录。Windows 可以启动 Docker Desktop 后双击 `Start-Demo.cmd`，也可以在项目根目录执行以下命令。

```sh
docker compose up -d
docker compose logs -f app
```

首次启动会下载 Java 21 和 Redis 7 镜像。稍等数秒，浏览器访问 [http://127.0.0.1:8080/](http://127.0.0.1:8080/)。按 Ctrl+C 退出日志查看，执行 `docker compose down` 停止项目。端口冲突时可把 Compose 文件的端口映射改为 `127.0.0.1:8090:8080`，用命令行启动后手动打开 8090。应用容器直接挂载压缩包内的 `release/stylepulse.jar`，不需要 npm 或 Maven。

**方式二，本机 JDK 17+ 和 Redis 7。** 让独立的 Redis 实例监听 127.0.0.1:6379，然后从项目根目录启动。

```sh
java -jar release/stylepulse.jar --spring.profiles.active=demo --server.address=127.0.0.1
```

Redis 地址可用 `--spring.data.redis.host=127.0.0.1 --spring.data.redis.port=6379` 指定。无需单独安装数据库或静态服务器。不要用文件管理器直接打开前端 HTML。启动时提示演示销量初始化失败，请先检查 Redis 是否可连接。

> 本项目用于本机练习，未实现用户认证和角色授权。请勿直接暴露在公网。工厂和消息消费沿用原有模拟实现，审批会改变本地数据，不会发送真实订单。H2 是内存库，重启会重置库存、规则、决策和凭证。`demo` 每次重启隔离 Redis 键并重新生成销量，默认配置不预置销量且会沿用原有 Redis 键。请使用专用演示实例。

## 五分钟演示路线

1. 在「运营总览」切换 24 小时、3 天和 7 天趋势。初始 3 款合计近 3 天销量 580 件、可售库存 398 件。图表按滚动时间窗汇总，横轴为每段结束时间。示例服装名称和 SVG 插图由前端提供，款号和业务数据来自服务端。
2. 打开 SH-2026-0001，查看 S 码断货、动销率 91.7% 和建议量 660 件。近 3 天销量 550，首单 600，命中 RT-STD-002 V3。周期系数 1.2、增长系数 1.0，上限 1,800 件，起订量 100 件。精确计算使用原始比例。按款录入销量不自动扣减库存，尺码近期销量来自独立的 SKU 快照。
3. 点击「创建决策单」，核对各尺码合计 660，再点击「批准并下发」。打开「产能排期」，找到 7 天后的 1 号厂 1 号线，确认从可用 800 变为 140 件。进入管理查看关联决策号。驳回不占产能。
4. 在「规则配置」把标准返单的增长系数改成 1.10。保存后重新诊断，已建决策仍保留 V3 和 660 件。系统用版本号拦截过期编辑。若发生冲突，关闭弹窗并根据新数据重新编辑。
5. 在「决策复盘」选择该决策，输入 726 件。影子方案多 66 件，差异率 10%，触发人工复核提示。仅对比数量，不会额外开单。可在「款式管理」筛选并导出 CSV，打开详情修改各尺码库存。
6. 要演示产能不足，重启演示服务后先在第 7 天排期手动预占 150 件，再审批 660 件的决策。剩余 650 件，系统挂起为「待产能」。重试不会再建一张单。预占不等于确认，独立凭证可手动确认，未确认凭证有过期时间。

## 开发和复现

### 构建

推荐 Node.js 22 或 24、npm、JDK 17 或 21 和 Maven 3.9。先构建前端，再在根目录打包。集成测试会操作 Redis 内的测试键，请使用独立实例。

```sh
cd web
npm ci
npm run build
cd ..
mvn clean package
java -jar stylepulse-start/target/stylepulse-start-1.0.0-SNAPSHOT.jar --spring.profiles.active=demo --server.address=127.0.0.1
```

`npm run build` 先做 Vue 类型检查。Maven 打包时把 `web/dist` 复制到 JAR 的 `static/`。如果手头只有源码且未生成 dist，单独运行 Maven 仍可启动 Java 接口，但不会有首页。Compose 使用预构建文件，改完源码请把新 JAR 复制到 `release/stylepulse.jar`，再执行 `docker compose up -d --force-recreate app`。本机和容器版本请避免同时占用 8080。

前端热更新可在 Java 服务运行时另开终端，在 `web` 目录执行 `npm run dev`，打开 Vite 打印的地址。Vite 代理 `/api` 至 127.0.0.1:8080，使用 Hash 路由支持子页刷新。修改前端后请重新执行生产构建和 Maven 打包，确保 JAR 中的页面同步更新。

### 页面与接口

| 功能 | Vue 入口 | 服务端接口 |
|---|---|---|
| 看板、趋势和状态管理 | Overview.vue、Trend.vue、api.ts | GET /api/workbench |
| 销量接入及去重提示 | SaleForm.vue | POST /api/events/sales |
| 款式诊断、导出和库存更正 | Catalog.vue | GET /api/workbench、PUT /api/workbench/stock |
| 开单、尺码核对、审批与产能重试 | Catalog.vue、Orders.vue | POST /api/replenish/decisions、POST /api/replenish/decisions/approve |
| 预占和确认 | Capacity.vue | POST /api/capacity/reserve、POST /api/capacity/confirm |
| 启停规则、更新优先级与系数 | Rules.vue | PUT /api/workbench/rules |
| 下发统计和方案差异 | Review.vue | GET /api/workbench/compare?liveQty=660&shadowQty=726 |

前端源文件位于 `web/src/`。后端保留原有 7 个接口，新增 4 个工作台接口。由 WorkbenchController 转交 WorkbenchQueryAppServiceImpl 和 WorkbenchAppServiceImpl。看板复用原有诊断和影子比较逻辑，7 天趋势和 3 天销量取自同一组 Redis 时间桶。操作成功或失败后重新拉取看板，防止页面乐观更新与实际库存、审批结果不一致。网络中断后页面会提示数据可能过期，重试前先核对服务端状态。

### 自动验证

`mvn test` 覆盖 34 个用例，包括 4 个新增的 MockMvc 测试。没有 Redis 时依赖 Redis 的用例会跳过，请核对测试输出中的 Skipped。浏览器验收为可选步骤，需要 Python 3、Playwright 和一套刚启动的 demo 服务。脚本会实际改动演示数据，测试前请勿手动开单。

```sh
python -m pip install playwright
python -m playwright install chromium
python scripts/smoke.py
```

脚本将截图写入 `screenshots/`。第二条场景需重启 demo 服务，设置环境变量 `TEST_SHORTAGE=1` 后再次运行脚本，验证驳回、产能挂起和重试。可通过 `CHROMIUM_PATH` 指定已有浏览器。示例见 [审批页面](docs/assets/approval.png)、[产能页面](docs/assets/capacity.png) 和 [移动端](docs/assets/mobile.png)。

### 范围和后续改进

看板最多取 200 款及最近 500 条决策中的正式单，汇总仅针对本次返回的数据，当前数据量适合单机演示。扩展时应实现服务端分页、批量加载 SKU 和明细、独立汇总查询以及多实例规则索引同步。实际接入工厂之前还需完善持久化、用户授权、审批审计、失败重试与产能对账。复盘只提供下发统计和数量比较，尚未接入真实到仓反馈。

## 简历参考

**StylePulse 服装返单决策系统 · Java 全栈项目**

基于 Spring Boot 3、Vue 3 和 TypeScript 实现从销量录入、款式诊断到返单审批及产能确认的业务流程。使用 Pinia 管理工作台数据，结合 ECharts 展示销量趋势，复用 Redis 分桶统计、RoaringBitmap 规则匹配和 Lua 产能预占。为库存及规则编辑加入版本校验，通过 MockMvc 与浏览器自动化验证重复录入、尺码总量、审批下发和产能不足等场景。

请按个人实际参与范围调整表述。历史设计及简历示例中的业务规模、性能百分比不代表本版本实测结果。

更多资料见 [后端模块及 API](BACKEND.md) 和 [业务方案](docs/01-business-case.md)。
