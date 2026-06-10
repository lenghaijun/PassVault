# 实施计划: PassVault 密码管理器

**分支**: `001-password-manager-android` | **日期**: 2026-06-10 | **规范**: [spec.md](./spec.md)
**输入**: 来自 `specs/001-password-manager-android/spec.md` 的功能规范

## 摘要

构建一个 Android 端的端到端加密密码管理器（PassVault），核心特性为本地 AES-256-GCM 加密存储、生物识别解锁、Android Autofill Framework 集成、密码健康检测及可选的端到端加密云同步（Google Drive / WebDAV）。采用 MVVM + Repository 架构，Jetpack Compose 构建 UI，Room + SQLCipher 作为本地加密数据库，Android Keystore 管理密钥。

## 技术背景

**语言/版本**: Kotlin 2.0+ / Android SDK 28+ (Android 9.0)
**主要依赖**: Jetpack Compose, Room, SQLCipher, Tink, BiometricPrompt, Autofill Framework, Hilt, Retrofit
**存储**: Room + SQLCipher（加密本地数据库）, EncryptedSharedPreferences（配置）, File Encryption（附件）
**测试**: JUnit5 + MockK（单元测试）, Espresso + Compose Testing（UI 测试）
**目标平台**: Android 9.0+ (API 28+)
**项目类型**: 单一项目 (Android App)
**性能目标**: 冷启动 < 2s, 生物识别解锁 < 1s, 列表滚动 60fps (500 条目)
**约束条件**: 加密/解密 < 100ms 每条目, 云同步 500 条目 < 30s (WiFi)
**规模/范围**: MVP 阶段支持 500 条目, 后续扩展至 10000+ 条目

## 章程检查

*门控: 必须在阶段 0 研究前通过. 阶段 1 设计后重新检查.*

| 原则 | 检查项 | 状态 |
|------|--------|------|
| I. 安全优先 | AES-256-GCM + PBKDF2(≥100k) + Android Keystore | ✅ |
| I. 安全优先 | 云端 E2EE，服务商无法解密 | ✅ |
| II. 隐私保护 | char[] 处理敏感数据，用完清零 | ✅ |
| II. 隐私保护 | FLAG_SECURE 防截图 | ✅ |
| III. 便利性不妥协 | 生物识别补充主密码（非替代） | ✅ |
| III. 便利性不妥协 | 自动锁定可配置 | ✅ |
| IV. 最小权限 | 仅请求必要权限 | ✅ |
| V. 开放与可迁移 | CSV/JSON 导入导出 | ✅ |

## 项目结构

### 文档(此功能)

```
specs/001-password-manager-android/
├── plan.md              # 此文件
├── research.md          # 阶段 0 输出
├── data-model.md        # 阶段 1 输出
├── quickstart.md        # 阶段 1 输出
├── contracts/           # 阶段 1 输出（同步 API 合约）
├── tasks.md             # 阶段 2 输出
└── checklists/          # 质量检查清单
```

### 源代码(仓库根目录)

```
app/
├── src/
│   ├── main/
│   │   ├── java/com/passvault/app/
│   │   │   ├── PassVaultApplication.kt      # Application 入口
│   │   │   ├── MainActivity.kt               # 主 Activity (Single Activity)
│   │   │   ├── di/                            # Hilt 依赖注入
│   │   │   │   ├── AppModule.kt
│   │   │   │   ├── DatabaseModule.kt
│   │   │   │   └── CryptoModule.kt
│   │   │   ├── data/
│   │   │   │   ├── local/
│   │   │   │   │   ├── db/
│   │   │   │   │   │   ├── AppDatabase.kt
│   │   │   │   │   │   ├── entity/
│   │   │   │   │   │   │   ├── PasswordEntryEntity.kt
│   │   │   │   │   │   │   ├── CategoryEntity.kt
│   │   │   │   │   │   │   └── AttachmentEntity.kt
│   │   │   │   │   │   └── dao/
│   │   │   │   │   │       ├── PasswordEntryDao.kt
│   │   │   │   │   │       ├── CategoryDao.kt
│   │   │   │   │   │       └── AttachmentDao.kt
│   │   │   │   │   ├── prefs/
│   │   │   │   │   │   └── EncryptedPrefs.kt
│   │   │   │   │   └── datastore/
│   │   │   │   │       └── UserPreferences.kt
│   │   │   │   ├── remote/
│   │   │   │   │   ├── sync/
│   │   │   │   │   │   ├── SyncService.kt
│   │   │   │   │   │   ├── GoogleDriveSync.kt
│   │   │   │   │   │   └── WebDavSync.kt
│   │   │   │   │   └── api/
│   │   │   │   │       └── HibpApi.kt
│   │   │   │   └── repository/
│   │   │   │       ├── PasswordRepository.kt
│   │   │   │       ├── CategoryRepository.kt
│   │   │   │       ├── SyncRepository.kt
│   │   │   │       └── HealthRepository.kt
│   │   │   ├── domain/
│   │   │   │   ├── model/
│   │   │   │   │   ├── PasswordEntry.kt
│   │   │   │   │   ├── Category.kt
│   │   │   │   │   ├── Attachment.kt
│   │   │   │   │   └── HealthReport.kt
│   │   │   │   ├── usecase/
│   │   │   │   │   ├── auth/
│   │   │   │   │   │   ├── SetupMasterPasswordUseCase.kt
│   │   │   │   │   │   ├── UnlockUseCase.kt
│   │   │   │   │   │   └── LockUseCase.kt
│   │   │   │   │   ├── password/
│   │   │   │   │   │   ├── GetPasswordsUseCase.kt
│   │   │   │   │   │   ├── SavePasswordUseCase.kt
│   │   │   │   │   │   ├── DeletePasswordUseCase.kt
│   │   │   │   │   │   └── SearchPasswordsUseCase.kt
│   │   │   │   │   ├── sync/
│   │   │   │   │   │   ├── SyncUseCase.kt
│   │   │   │   │   │   └── ImportUseCase.kt
│   │   │   │   │   └── health/
│   │   │   │   │       └── CheckHealthUseCase.kt
│   │   │   │   └── service/
│   │   │   │       └── CryptoService.kt
│   │   │   ├── ui/
│   │   │   │   ├── navigation/
│   │   │   │   │   └── NavGraph.kt
│   │   │   │   ├── theme/
│   │   │   │   │   ├── Theme.kt
│   │   │   │   │   ├── Color.kt
│   │   │   │   │   └── Typography.kt
│   │   │   │   ├── screen/
│   │   │   │   │   ├── lock/
│   │   │   │   │   │   ├── LockScreen.kt
│   │   │   │   │   │   └── LockViewModel.kt
│   │   │   │   │   ├── setup/
│   │   │   │   │   │   ├── SetupScreen.kt
│   │   │   │   │   │   └── SetupViewModel.kt
│   │   │   │   │   ├── list/
│   │   │   │   │   │   ├── PasswordListScreen.kt
│   │   │   │   │   │   └── PasswordListViewModel.kt
│   │   │   │   │   ├── detail/
│   │   │   │   │   │   ├── DetailScreen.kt
│   │   │   │   │   │   └── DetailViewModel.kt
│   │   │   │   │   ├── editor/
│   │   │   │   │   │   ├── EditorScreen.kt
│   │   │   │   │   │   └── EditorViewModel.kt
│   │   │   │   │   ├── generator/
│   │   │   │   │   │   ├── GeneratorScreen.kt
│   │   │   │   │   │   └── GeneratorViewModel.kt
│   │   │   │   │   ├── settings/
│   │   │   │   │   │   ├── SettingsScreen.kt
│   │   │   │   │   │   └── SettingsViewModel.kt
│   │   │   │   │   ├── health/
│   │   │   │   │   │   ├── HealthScreen.kt
│   │   │   │   │   │   └── HealthViewModel.kt
│   │   │   │   │   └── sync/
│   │   │   │   │       ├── SyncScreen.kt
│   │   │   │   │       └── SyncViewModel.kt
│   │   │   │   └── component/
│   │   │   │       ├── PasswordCard.kt
│   │   │   │       ├── SearchBar.kt
│   │   │   │       ├── CategoryChip.kt
│   │   │   │       └── SecureTextField.kt
│   │   │   └── service/
│   │   │       ├── AutofillService.kt
│   │   │       └── LockService.kt
│   │   ├── androidTest/                       # Instrumented tests
│   │   └── test/                              # Unit tests
│   └── res/
├── build.gradle.kts
└── proguard-rules.pro
```

**结构决策**: 采用 Android 单模块 MVVM + Clean Architecture 分层结构。`data/` 层处理 Room + SQLCipher 和远程同步，`domain/` 层包含业务逻辑（UseCase + 模型），`ui/` 层使用 Jetpack Compose 实现。

## 复杂度跟踪

*此项目无章程违规需要证明。* 所有架构选择均符合章程原则：

- 单模块结构符合 Android App 最佳实践，复杂性可管理
- Room + SQLCipher 直接提供加密数据库，无需额外抽象层
- Tink 库封装 AES-256-GCM 操作，简化加密实现
- 无过度工程化风险
