# PassVault

端到端加密的 Android 密码管理器，安全存储、生成和自动填充密码。

## 功能特性

| 特性 | 说明 |
|------|------|
| **加密存储** | AES-256-GCM 加密，PBKDF2 (120k 迭代) 密钥派生，Android Keystore 硬件保护 |
| **生物识别解锁** | 指纹/面部识别快速解锁，退后台自动锁定（可配置超时） |
| **密码生成器** | 可配置长度 8-64 位，支持大小写字母、数字、符号组合 |
| **密码健康检查** | 弱密码检测、重复密码检测、Have I Been Pwned 泄露查询（k-anonymity） |
| **自动填充** | Android AutofillService 集成，浏览器和第三方 App 自动填充 |
| **搜索与分类** | 全文搜索、自定义分类筛选、收藏标记 |
| **数据导入/导出** | 加密 JSON 导出、CSV 导入/导出（含字段映射） |
| **云同步** | Google Drive / WebDAV 端到端加密同步，冲突检测与合并 |
| **附件存储** | 密码条目关联附件（图片/文件），加密存储 |
| **安全防护** | 防截图/录屏（FLAG_SECURE）、char[] 内存清零、10 次错误锁定策略 |

## 技术栈

| 类别 | 技术 |
|------|------|
| 语言 | Kotlin 2.0+ |
| 最低 SDK | Android 9.0 (API 28) |
| UI | Jetpack Compose + Material 3 |
| 数据库 | Room + SQLCipher（加密本地数据库） |
| 加密 | Tink (AES-256-GCM)、PBKDF2-HMAC-SHA256 |
| 认证 | BiometricPrompt API、Android Keystore |
| DI | Hilt |
| 网络 | Retrofit + OkHttp |
| 同步 | Google Drive API、WebDAV 协议 |
| 测试 | JUnit 4 + MockK |

## 架构

MVVM + Clean Architecture 分层结构：

```
ui/          # Compose UI (Screen + ViewModel)
domain/      # 业务逻辑 (UseCase + Model + Service)
data/        # 数据层 (DAO + Repository + Remote API)
di/          # Hilt 依赖注入
service/     # Android 系统服务 (Autofill + Lock)
```

## 快速开始

### 环境要求

- Android Studio Hedgehog (2023.1.1) 或更新版本
- JDK 17
- Android SDK 34
- Gradle 8.5+

### 构建与运行

```bash
# 构建 Debug 版本
./gradlew assembleDebug

# 运行单元测试
./gradlew test

# 运行 Instrumented 测试（需模拟器/真机）
./gradlew connectedAndroidTest
```

在 Android Studio 中打开项目 → Run 'app' → 选择 API 28+ 设备。

### 质量检查

```bash
# 一键质量检查：业务逻辑测试 + 编译检查 + 安全审查
bash scripts/check.sh
```

## 项目结构

```
app/
├── src/main/java/com/passvault/app/
│   ├── PassVaultApplication.kt      # Application 入口（Tink 初始化）
│   ├── MainActivity.kt              # Single Activity 宿主
│   ├── di/                          # Hilt 依赖注入模块
│   ├── data/
│   │   ├── local/db/                # Room 数据库 (Entity + DAO)
│   │   ├── local/prefs/             # EncryptedSharedPreferences
│   │   ├── remote/api/              # Have I Been Pwned API
│   │   ├── remote/sync/             # Google Drive / WebDAV 同步
│   │   └── repository/              # 数据仓库层
│   ├── domain/
│   │   ├── model/                   # 领域模型
│   │   ├── usecase/                 # 业务用例
│   │   └── service/                 # 加密服务
│   ├── ui/
│   │   ├── navigation/              # Compose 导航图
│   │   ├── theme/                   # Material 3 主题
│   │   ├── screen/                  # 各功能页面
│   │   └── component/               # 可复用组件
│   └── service/                     # 系统服务 (Autofill, Lock)
├── src/test/                        # 单元测试
└── src/androidTest/                 # Instrumented 测试

specs/001-password-manager-android/   # 功能规范文档
scripts/                              # 质量检查脚本
```

## 安全模型

- 主密码不可找回（设计如此），建议设置后妥善保管
- 所有密码数据使用 AES-256-GCM 加密，密钥由主密码通过 PBKDF2 派生
- 加密密钥托管在 Android Keystore (TEE/StrongBox) 中，不可导出
- 云同步数据为端到端加密，服务商无法解密
- 敏感数据使用 `char[]` 处理，使用后立即清零
- App 防截图/录屏，后台自动锁定

## 许可证

Proprietary
