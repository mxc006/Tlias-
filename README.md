#  Tlias HRMS 后端

基于 Spring Boot + MyBatis 的企业级人力资源管理系统后端接口服务，提供部门管理、员工管理、登录认证、操作日志、头像上传等功能，并引入 Redis 缓存加速。

## 技术栈

| 层级 | 技术选型 |
| :--- | :--- |
| 后端框架 | Spring Boot 2.7.x、Spring MVC、MyBatis |
| 安全与控制 | JWT、Spring AOP、Spring Transaction、Filter / Interceptor |
| 数据库 | MySQL 8.0、PageHelper、JDBC |
| 缓存 | Redis（Spring Data Redis + StringRedisTemplate） |
| 工程化 | Maven、Git、Docker、Docker Compose |

## 功能模块

| 模块 | 描述 |
| :--- | :--- |
| 部门管理 | 部门增删改查，支持列表缓存（Redis） |
| 员工管理 | 员工信息维护、条件分页查询（含缓存）、批量操作 |
| 登录认证 | 基于 JWT 令牌的登录鉴权，密码加密存储 |
| 操作日志 | 通过 AOP + 自定义注解无侵入式记录用户操作轨迹 |
| 数据看板 | 员工总数、部门分布等统计数据可视化 |
| 头像上传 | 对接阿里云 OSS 实现文件上传与回显 |

## 项目结构

```
src/main/java/com/tianming/
├── controller/      # 控制层
├── service/         # 业务层（含缓存逻辑）
├── mapper/          # MyBatis 数据访问层
├── pojo/            # 实体类、DTO、VO
├── utils/           # JWT、RedisCacheUtils 等工具类
├── annotation/      # 自定义注解（如 @Log）
├── aspect/          # AOP 切面（操作日志）
├── config/          # 配置类（Redis、OSS、拦截器）
└── exception/       # 全局异常处理

src/main/resources/
├── application.yml  # 核心配置文件（含数据库、Redis）
└── mapper/          # MyBatis XML 映射文件
```

## 快速开始

### 环境要求
- JDK 11+
- MySQL 8.0+
- Redis 6.0+（必须启动，否则缓存功能不可用）
- Maven 3.6+

### 1. 克隆项目
```bash
git clone https://github.com/mxc006/TliasHRMS.git
cd TliasHRMS
```

### 2. 启动 Redis
```bash
# Windows：双击 redis-server.exe
# Linux：redis-server /etc/redis.conf
redis-cli ping   # 应返回 PONG
```

### 3. 配置 application.yml
```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/tlias?useSSL=false&serverTimezone=Asia/Shanghai
    username: root
    password: your_password
  redis:
    host: localhost
    port: 6379
    password: your_redis_password
    database: 0
```

### 4. 导入 SQL
将项目中的 `tlias.sql` 导入 MySQL 数据库。

### 5. 启动后端
```bash
mvn clean package
java -jar target/tlias-1.0.jar
```

默认运行在 `http://localhost:8080`

### 6. Docker 一键部署（可选）
```bash
docker-compose up -d
```

## 缓存设计

- 部门列表缓存：key `dept:list`，过期 10 分钟
- 员工分页缓存：key `emp:page:页码:size:条数:条件`，过期 5 分钟
- 员工详情缓存：key `emp:detail:员工ID`，过期 10 分钟
- 增删改操作后主动清除相关缓存，保证数据一致性

## 核心亮点

- Redis 缓存加速：通过自定义 `RedisCacheUtils` 工具类统一管理 Key 生成与批量清理，有效降低数据库压力。
- 数据一致性保障：使用 `@Transactional` 注解确保新增员工时多表插入的原子性。
- 无侵入式日志：Spring AOP + 自定义 `@Log` 注解自动记录操作轨迹。
- 用户上下文管理：`ThreadLocal` 在请求链路中传递当前登录用户信息。
- 统一异常处理：全局异常拦截器返回规范化错误码。
- 前后端联调优化：Axios 拦截器统一注入 Token，自动处理 401 跳转。

## 数据库设计简图

```
+-------------+        +-------------+
|   dept      |        |   emp       |
|-------------|        |-------------|
| id (PK)     |<-------| dept_id (FK)|
| name        |        | id (PK)     |
| create_time |        | name        |
| update_time |        | gender      |
+-------------+        | salary      |
                       | image       |
                       | entry_date  |
                       | create_time |
                       | update_time |
                       +-------------+
```

## 接口文档（部分）

| 方法 | 路径 | 描述 | 权限 |
| :--- | :--- | :--- | :--- |
| POST | /login | 登录认证 | 公开 |
| GET | /depts | 查询全部部门（含缓存） | 需认证 |
| GET | /emps | 员工条件分页查询（含缓存） | 需认证 |
| POST | /emps | 新增员工（自动清缓存） | 需认证 |
| PUT | /emps | 修改员工信息（自动清缓存） | 需认证 |
| DELETE | /emps/{id} | 删除员工（自动清缓存） | 需认证 |
| POST | /upload | 上传头像（OSS） | 需认证 |

## 后续迭代计划

- [ ] 引入 Redis 分布式锁解决并发问题
- [ ] 增加缓存预热机制
- [ ] 完善权限管理（RBAC 模型）
- [ ] 集成 Swagger/Knife4j 自动生成接口文档

## 前端仓库

👉 [TliasHRMS-Frontend](https://github.com/mxc006/vue-tlias-management)

## 许可证

MIT

---

作者：王德成
邮箱：2146842793@qq.com
GitHub：[github.com/mxc006](https://github.com/mxc006)