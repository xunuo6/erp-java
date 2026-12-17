# 企业进销存智能管理系统 · Java 企业级版本

> 依据老师中期检查建议：「先按目前设计用 Python 完成，之后再使用 Java 做一个版本（更适合企业级开发）」而构建。
>
> 本版本是**独立仓库**，与 Python(Flask) 版本**功能完全等价**：15 张表、74 个 API 接口、12 个前端页面。
> 本仓库自带 `frontend/` 前端目录——Java 后端直接托管它，前端零改动即可运行，无需依赖任何外部项目。

## 技术栈

| 层次 | 技术 |
|------|------|
| 后端框架 | Spring Boot 3.2.5 |
| 持久层 | MyBatisPlus 3.5.5（BaseMapper + 注解 SQL + 分页插件） |
| 数据库 | MySQL 8.x |
| JDK | 17+（已在 JDK 21 编译通过） |
| 构建 | Maven 3.9+ |
| 前端 | 本仓库自带 `frontend/`（原生 HTML/CSS/JS SPA） |
| AI 助手 | 只读意图路由 + 本地答案 + 可选 OpenAI 兼容模型 |

## 环境要求

- **JDK 17 或更高**（推荐 17 / 21）
- **Maven 3.9+**（或用 IDE 自带 Maven）
- **MySQL 8.x**（仅正式模式需要；快速演示模式用内置 H2，无需安装）

> 本机已配置好 `JAVA_HOME`、`MAVEN_HOME` 并加入 `PATH`，新开终端即可直接使用 `mvn` 命令。
> 若换机器，请按上面三项自行安装并把 `bin` 目录加入 `PATH`。

## 快速启动

### 方式 A：一键启动（推荐，无需 MySQL）

直接双击项目根目录的 **`run.bat`**（Windows）。它使用内置的 H2 内存数据库 + 演示数据，
无需安装或配置 MySQL，启动后浏览器打开 **http://localhost:8080** 即可看到完整前端。

在 PowerShell / CMD 中手动等价执行：

```powershell
cd C:\Users\31419\Desktop\erp-java
mvn spring-boot:test-run -Dspring-boot.run.profiles=test
```

> `test-run` 走测试类路径，自动加载 `application-test.yml`（H2）+ `schema-h2.sql` + 演示数据。
> 该模式数据仅存于内存，重启即还原，适合演示与开发调试。若需换端口，追加
> `-Dspring-boot.run.arguments=--server.port=8081`。

### 方式 B：正式模式（MySQL 持久化）

#### 1. 配置数据库

编辑 `src/main/resources/application.yml`，修改 MySQL 账号密码：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/erp_db?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true
    username: root          # 改成你的 MySQL 用户名
    password: root          # 改成你的 MySQL 密码
```

> 数据库 `erp_db` 及 15 张表会在首次启动时由 `schema.sql` 自动创建（幂等，`IF NOT EXISTS`）。
> 若 MySQL 用户没有建库权限，请手动执行：
> ```bash
> mysql -u root -p < src/main/resources/schema.sql
> ```
> 并将 `application.yml` 中 `spring.sql.init.mode` 改为 `never`。

#### 2. 启动服务

在本仓库根目录（独立仓库，无需进入任何子目录）执行：

```bash
mvn spring-boot:run
```

或打包后运行：

```bash
mvn -DskipTests package
java -jar target/erp-management-system-1.0.0.jar
```

浏览器打开：**http://localhost:8080**

首次启动会自动初始化演示数据（3 供应商 / 3 客户 / 8 商品），逻辑与 Python 版 `init_demo_data()` 一致。

### 3. 前端说明

Java 后端通过 `WebConfig` 托管仓库自带的 `frontend/` 目录（默认相对项目根目录，可用 `-Dfrontend.dir=绝对路径` 覆盖）。
前端 `const API = ''`（同源请求），因此**无需修改任何前端代码**即可访问全部接口。

> 注意：请用 `mvn spring-boot:run` 或 IDE 在项目根目录启动，或打包后用 `java -jar` 在项目根目录运行，确保能找到 `frontend/` 目录。

如需前后端分离部署，给前端页面设置 `const API = 'http://localhost:8080'`，并确认 `WebConfig.allowedOriginPatterns("*")` 已开启跨域（默认已开启）。

## AI 助手（可选）

默认使用**本地白名单答案**（无需联网）。若要接入 OpenAI 兼容的大模型，设置三个环境变量后重启：

```bash
export ERP_AI_BASE_URL=https://your-relay/v1
export ERP_AI_API_KEY=sk-xxxx
export ERP_AI_MODEL=gpt-4o-mini
```

模型只负责把「只读工具」返回的真实数据总结成自然语言，**不能执行任何写操作**（与 Python 版一致）。任一变量缺失则自动回退到本地模式。

## 与 Python 版的对应关系

| 模块 | Python (Flask) | Java (SpringBoot) |
|------|----------------|-------------------|
| 应用入口 | `backend/app.py` | `ErpApplication.java` |
| 数据模型 | SQLAlchemy Model | `entity/` 15 个实体 |
| 数据库访问 | SQLAlchemy Session | MyBatisPlus `mapper/` |
| 库存核心 | `update_inventory()` | `InventoryService.updateInventory()` |
| 明细校验 | `validate_order_items()` | `InventoryService.validateOrderItems()` |
| 事务 | `transaction()` 上下文 | `@Transactional` |
| 助手回答层 | `backend/agent.py` | `AgentService` |
| 统计报表 | `/api/stats/*` | `StatsMapper` + `StatsService` |
| 建表 | `schema.sql`(SQLite) | `src/main/resources/schema.sql`(MySQL) |
| 演示数据 | `init_demo_data()` | `DataInitializer` |

## 接口覆盖清单（74 个）

- 仪表盘：`/api/dashboard`
- 商品：`/api/products`(增删改查)、`batch-delete`、`import`、`template`
- 供应商：`/api/suppliers`(增删改查)
- 客户：`/api/customers`(增删改查)
- 采购：`/api/purchase-orders`(列表/创建)、`approve`/`pay`/`receive`、`batch-delete`
- 销售：`/api/sales-orders`(列表/创建)、`confirm`/`collect`/`ship`/`complete`、`batch-delete`
- 库存：`/api/inventory`、`returnable`、`alerts`、`logs`、`adjust`
- 统计：`/api/stats/sales-rank`、`sales-trend`、`profit-products`、`profit-orders`
- 对账：`/api/reconciliation/customers`、`/api/reconciliation/suppliers`
- AI 助手：`/api/agent/ask`
- 供应商退货：`/api/return-orders`(列表/创建)、`submit`/`approve`/`return`/`refund`/`complete`/`cancel`、`batch-delete`
- 客户退货：`/api/customer-returns`(列表/创建)、`submit`/`approve`/`receive`/`refund`/`complete`/`cancel`、`batch-delete`
- 报损：`/api/damage-reports`(列表/创建)、`submit`/`approve`/`execute`/`cancel`、`batch-delete`
- 报溢：`/api/overflow-reports`(列表/创建)、`submit`/`approve`/`execute`/`cancel`、`batch-delete`

## 保持等价的关键行为

1. **分页格式**：所有列表接口返回 `{data, total, page, per_page, total_pages}`；统计接口返回裸数组。
2. **历史成本快照**：销售下单时写入 `cost_price = 商品采购价`，利润报表用快照成本，不随后续改价漂移。
3. **库存原子性**：所有库存变动经 `updateInventory`，由 `@Transactional` 保证整单回滚；状态机保证入库/出库只执行一次。
4. **报溢语义**：与 Python 版一致，执行报溢时对库存做 `-quantity`（保留原系统行为）。
5. **字段命名**：Jackson 全局 `SNAKE_CASE`，与前端 `snake_case` 字段完全一致。
