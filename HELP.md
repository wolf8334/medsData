# 家庭用药记录系统

Spring Boot 4、MySQL 8、JdbcTemplate；B/S 页面为原生 HTML/JS，Android 原生工程见 [`android/README.md`](android/README.md)。

## 构建与运行

当前后端使用 Java 26。发布时先停止正在运行的旧 JAR，再在仓库根目录执行：

```powershell
mvn.cmd clean package
java -jar target/medsdata-0.0.1-SNAPSHOT.jar
```

Windows 上运行中的 JAR 可能被进程锁定，须先停旧进程再执行 `mvn clean package`。默认服务端口为 `8088`，访问 `http://localhost:8088/`；若设置了 `APP_GATE_ENTRY`，须先访问对应入口路径。服务启动前需设置数据库口令环境变量 `MySQLPWD`。默认数据库为本机 MySQL 的 `medsdata`，连接参数见 `src/main/resources/application.properties`。本地 Android 联调使用独立测试库，启动方式见 `android/README.md`。

## 页面与新接口

- `/index.html`：月历与今日早晚服药记录。
- `/history.html`：历史记录。
- `/plans.html`：用药方案版本管理。
- `/drugs.html`：药品管理。
- `/stock.html`：按人和药品显示库存可维持天数、库存与流水。
- `/persons.html`：用药人管理。
- `GET /api/stocks/coverage`：按今日生效方案，合并同一药品的早晚每日用量，用现有库存除以日用量并向下取整；每人的天数取其所有药品中最短值。仅计算启用的用药人，未设置生效方案或明细时返回原因。当前用量和库存都按片、粒等计数，不做质量单位换算。
