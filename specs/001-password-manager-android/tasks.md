# 任务: PassVault 密码管理器

**输入**: 来自 `specs/001-password-manager-android/` 的设计文档
**前置条件**: plan.md(✓)、spec.md(✓)、research.md(✓)、data-model.md(✓)、contracts/(✓)

**测试**: 不包含测试任务（规范未要求 TDD）。测试将在实施完成后统一编写。

**组织结构**: 任务按用户故事分组，每个故事独立实施和测试。

## 格式: `[ID] [P] [Story] 描述`
- **[P]**: 可并行运行（不同文件，无依赖关系）
- **[Story]**: 所属用户故事（US1、US2、US3...）

---

## 阶段 1: 设置（共享基础设施）

**目的**: Android 项目初始化和基本结构

- [ ] T001 创建 Android 项目结构，配置 Gradle (compileSdk 34, minSdk 28, Kotlin 2.0+)
- [ ] T002 在 `app/build.gradle.kts` 中添加所有依赖（Compose、Room、SQLCipher、Tink、Hilt、Biometric、Retrofit）
- [ ] T003 [P] 配置 ktlint 和 detekt 代码检查规则
- [ ] T004 [P] 配置 ProGuard/R8 规则（包含 Tink 和 SQLCipher 保留规则）
- [ ] T005 [P] 创建 `.gitignore` 文件（排除 keystore、google-services.json 等）

---

## 阶段 2: 基础（阻塞前置条件）

**目的**: 在任何用户故事可以实施之前必须完成的核心基础设施

**⚠️ 关键**: 在此阶段完成之前，无法开始任何用户故事工作

- [ ] T006 创建 `PassVaultApplication.kt`（Hilt Application 入口，初始化 Tink 加密库）
- [ ] T007 [P] 创建 `di/` 目录，实现 `AppModule.kt`（提供 Hilt 单例绑定）
- [ ] T008 [P] 创建 `di/CryptoModule.kt`（提供 CryptoService、Keystore 管理器绑定）
- [ ] T009 [P] 创建 `di/DatabaseModule.kt`（提供 Room + SQLCipher 数据库绑定）
- [ ] T010 创建 `data/local/db/` 目录，实现 Room 数据库和加密密钥管理：
  - `AppDatabase.kt`: Room 数据库类，使用 SQLCipher OpenHelperFactory
  - `entity/PasswordEntryEntity.kt`: 密码条目实体
  - `entity/CategoryEntity.kt`: 分类实体
  - `entity/AttachmentEntity.kt`: 附件实体
- [ ] T011 [P] 创建 `dao/PasswordEntryDao.kt`（CRUD 操作 + 搜索 + 筛选）
- [ ] T012 [P] 创建 `dao/CategoryDao.kt`（CRUD + 按 sort_order 排序）
- [ ] T013 [P] 创建 `dao/AttachmentDao.kt`（CRUD + 按 entry_id 查询）
- [ ] T014 创建 `domain/service/CryptoService.kt`（核心加密服务）：
  - `deriveKeyFromPassword()`: PBKDF2-HMAC-SHA256 密钥派生（100k 迭代）
  - `encrypt()`/`decrypt()`: AES-256-GCM 加密/解密
  - `generateNonce()`: 生成 12 字节随机 nonce
  - 密钥缓存在内存（使用完毕后可选清除）
- [ ] T015 [P] 创建 `data/local/prefs/EncryptedPrefs.kt`（EncryptedSharedPreferences 封装）
- [ ] T016 创建 `ui/theme/Theme.kt`、`Color.kt`、`Typography.kt`（Material 3 主题，支持暗色模式）
- [ ] T017 创建 `ui/navigation/NavGraph.kt`（Compose Navigation 路由图，含锁定状态守卫）
- [ ] T018 创建 `AndroidManifest.xml` 完整声明（Activity、Biometric、AutofillService、FLAG_SECURE）

**检查点**: 基础就绪 — 现在可以开始并行实施用户故事

---

## 阶段 3: 用户故事 1 - 基础密码管理与加密存储 (优先级: P1) 🎯 MVP

**目标**: 用户可设置主密码，添加/查看/编辑/删除加密密码条目

**独立测试**: 安装 App → 设置主密码 → 添加 3 个密码条目 → 关闭 App → 重新打开 → 输入主密码 → 验证 3 个条目可见可编辑 → 删除 1 个 → 验证仅剩 2 个 → 检查数据库密码字段为密文

### 用户故事 1 的实施

- [ ] T019 [P] [US1] 创建 `domain/model/PasswordEntry.kt`（领域模型）
- [ ] T020 [P] [US1] 创建 `domain/model/Category.kt`（领域模型）
- [ ] T021 [US1] 创建 `data/repository/PasswordRepository.kt`（协调 DAO + CryptoService，实现加密读写）
- [ ] T022 [P] [US1] 创建 `data/repository/CategoryRepository.kt`（基础 CRUD，预设分类初始化）
- [ ] T023 [US1] 创建 `domain/usecase/auth/SetupMasterPasswordUseCase.kt`（主密码设置流程）
- [ ] T024 [US1] 创建 `domain/usecase/auth/UnlockUseCase.kt`（主密码验证解密流程）
- [ ] T025 [US1] 创建 `domain/usecase/password/GetPasswordsUseCase.kt`
- [ ] T026 [US1] 创建 `domain/usecase/password/SavePasswordUseCase.kt`
- [ ] T027 [US1] 创建 `domain/usecase/password/DeletePasswordUseCase.kt`
- [ ] T028 [P] [US1] 创建 `ui/screen/setup/SetupScreen.kt` + `SetupViewModel.kt`（主密码设置 UI）
- [ ] T029 [P] [US1] 创建 `ui/screen/lock/LockScreen.kt` + `LockViewModel.kt`（解锁 UI）
- [ ] T030 [P] [US1] 创建 `ui/component/SecureTextField.kt`（安全文本输入组件，char[] 处理核心）
- [ ] T031 [US1] 创建 `ui/screen/list/PasswordListScreen.kt` + `PasswordListViewModel.kt`（密码列表 UI，空状态/有数据）
- [ ] T032 [US1] 创建 `ui/screen/editor/EditorScreen.kt` + `EditorViewModel.kt`（添加/编辑密码 UI）
- [ ] T033 [US1] 创建 `ui/screen/detail/DetailScreen.kt` + `DetailViewModel.kt`（密码详情 UI）
- [ ] T034 [P] [US1] 创建 `ui/component/PasswordCard.kt`（密码列表项卡片组件）
- [ ] T035 [US1] 在 `MainActivity.kt` 和 `NavGraph.kt` 中集成 US1 所有页面路由

**检查点**: 此时，用户故事 1 完全功能化且可独立测试（MVP 就绪）

---

## 阶段 4: 用户故事 2 - 生物识别快速解锁与自动锁定 (优先级: P1)

**目标**: 用户可通过指纹/面部解锁，App 退后台自动锁定

**独立测试**: 启用指纹解锁 → 锁定 App → 用已注册指纹解锁成功 → 退到后台 → 等待锁定 → 重新打开需再次解锁

### 用户故事 2 的实施

- [ ] T036 [US2] 创建 `domain/usecase/auth/LockUseCase.kt`（自动锁定逻辑，超时检测）
- [ ] T037 [P] [US2] 在 `UnlockUseCase` 中添加生物识别验证流程（BiometricPrompt + CryptoObject）
- [ ] T038 [P] [US2] 创建 `ui/screen/lock/BiometricHelper.kt`（指纹/面部识别 UI 封装）
- [ ] T039 [US2] 在 `LockScreen.kt` 中添加生物识别按钮和自动触发逻辑
- [ ] T040 [US2] 创建 `service/LockService.kt`（监听 App 生命周期，触发自动锁定）
- [ ] T041 [US2] 在 `MainActivity.kt` 中集成生命周期监听和 FLAG_SECURE 设置

**检查点**: 生物识别和自动锁定功能完整

---

## 阶段 5: 用户故事 3 - 密码生成器与安全检测 (优先级: P2)

**目标**: 内置密码生成器 + 弱密码/重复密码/泄露检测

**独立测试**: 生成 20 位密码 → 验证复杂度 → 运行健康检查 → 正确标记弱密码和重复密码

### 用户故事 3 的实施

- [ ] T042 [US3] 创建 `domain/model/HealthReport.kt`（健康报告模型）
- [ ] T043 [P] [US3] 创建 `domain/usecase/health/CheckHealthUseCase.kt`（弱密码、重复检测逻辑）
- [ ] T044 [P] [US3] 创建 `data/remote/api/HibpApi.kt`（Have I Been Pwned k-anonymity API 接口，Retrofit）
- [ ] T045 [P] [US3] 创建 `data/repository/HealthRepository.kt`（协调健康检查数据源）
- [ ] T046 [P] [US3] 创建 `ui/screen/generator/GeneratorScreen.kt` + `GeneratorViewModel.kt`（密码生成器 UI）
- [ ] T047 [P] [US3] 创建 `ui/screen/health/HealthScreen.kt` + `HealthViewModel.kt`（健康检查结果 UI）
- [ ] T048 [US3] 在编辑器界面集成"生成密码"按钮

**检查点**: 密码生成和健康检查功能完整

---

## 阶段 6: 用户故事 4 - 搜索、分类与组织 (优先级: P2)

**目标**: 全文搜索、按分类/收藏筛选

**独立测试**: 添加 20 个条目 → 搜索"google"→ 仅显示匹配 → 按"银行"筛选 → 仅显示银行条目 → 收藏某条目 → 在收藏中可见

### 用户故事 4 的实施

- [ ] T049 [US4] 创建 `domain/usecase/password/SearchPasswordsUseCase.kt`（全文搜索 + 筛选逻辑）
- [ ] T050 [P] [US4] 创建 `ui/component/SearchBar.kt`（搜索栏组件，实时搜索）
- [ ] T051 [P] [US4] 创建 `ui/component/CategoryChip.kt`（分类筛选 Chips 组件）
- [ ] T052 [US4] 在 `PasswordListScreen.kt` 中集成搜索、分类筛选、收藏筛选功能
- [ ] T053 [US4] 在 `EditorScreen.kt` 中添加分类选择下拉框

**检查点**: 搜索和分类筛选功能完整

---

## 阶段 7: 用户故事 5 - 自动填充服务 (优先级: P2)

**目标**: Android Autofill 框架集成，在浏览器和第三方 App 中自动填写密码

**独立测试**: 启用自动填充 → 在 Chrome 打开已存网站 → 点击输入框 → 弹出建议 → 指纹验证 → 填入用户名密码

### 用户故事 5 的实施

- [ ] T054 [US5] 创建 `service/AutofillService.kt`（继承 AutofillService，实现 onFillRequest/onSaveRequest）
- [ ] T055 [US5] 在 `AndroidManifest.xml` 中声明 AutofillService（含 meta-data 配置）
- [ ] T056 [US5] 创建 `res/xml/autofill_service.xml`（Autofill 服务配置文件）
- [ ] T057 [US5] 在 `PasswordRepository.kt` 中添加按域名/包名匹配密码条目方法
- [ ] T058 [US5] 在 App 内部添加自动填充启用引导流程（检测是否已启用，引导至系统设置）
- [ ] T059 [US5] 实现自动填充的身份验证弹窗（复用 BiometricHelper）

**检查点**: 自动填充服务完整，可在第三方 App 中使用

---

## 阶段 8: 用户故事 6 - 数据导出/导入与备份 (优先级: P3)

**目标**: 加密 JSON 导出、CSV 导出（含警告）、CSV/JSON 导入

**独立测试**: 导出加密 JSON → 清空数据库 → 导入还原 → 验证所有条目 → 导出 CSV → 验证格式

### 用户故事 6 的实施

- [ ] T060 [US6] 创建 `domain/usecase/sync/ImportUseCase.kt`（CSV/JSON 解析 + 字段映射 + 验证）
- [ ] T061 [P] [US6] 创建 `domain/usecase/sync/ExportUseCase.kt`（加密 JSON + CSV 导出逻辑）
- [ ] T062 [P] [US6] 创建 `ui/screen/settings/ExportScreen.kt`（导出界面，格式选择和密码确认）
- [ ] T063 [P] [US6] 创建 `ui/screen/settings/ImportScreen.kt`（导入界面，文件选择 + 预览 + 结果摘要）
- [ ] T064 [US6] 在设置页面添加"导入/导出"入口

**检查点**: 导入导出功能完整

---

## 阶段 9: 用户故事 7 - 云同步 (优先级: P3)

**目标**: Google Drive + WebDAV 端到端加密同步

**独立测试**: 设备 A 添加密码 → 同步到 Google Drive → 设备 B 拉取 → 验证密码出现 → 设备 B 修改 → 同步 → 设备 A 拉取 → 验证更新

### 用户故事 7 的实施

- [ ] T065 [US7] 创建 `domain/model/SyncConfig.kt` 和相应 Room Entity
- [ ] T066 [US7] 创建 `data/remote/sync/SyncDataPack.kt`（同步数据包 JSON 序列化/反序列化）
- [ ] T067 [P] [US7] 创建 `data/remote/sync/GoogleDriveSync.kt`（Google Drive API 集成，上传/下载/检查）
- [ ] T068 [P] [US7] 创建 `data/remote/sync/WebDavSync.kt`（WebDAV 客户端，PUT/GET/PROPFIND）
- [ ] T069 [US7] 创建 `data/repository/SyncRepository.kt`（同步编排：加密包 → 上传 → 下载 → 解密 → 合并）
- [ ] T070 [US7] 创建 `domain/usecase/sync/SyncUseCase.kt`（同步触发 + 冲突检测 + 合并策略）
- [ ] T071 [P] [US7] 创建 `ui/screen/sync/SyncScreen.kt` + `SyncViewModel.kt`（同步设置和触发 UI）
- [ ] T072 [US7] 在设置页面添加"云同步"入口

**检查点**: 云同步功能完整

---

## 阶段 10: 用户故事 8 - 附件存储 (优先级: P4)

**目标**: 密码条目关联加密附件（图片/文件）

**独立测试**: 在详情页添加图片附件 → 加密存储 → 重新打开 → 附件可查看 → 删除条目 → 附件级联删除

### 用户故事 8 的实施

- [ ] T073 [US8] 创建 `domain/usecase/password/SaveAttachmentUseCase.kt`（附件加密存储逻辑）
- [ ] T074 [P] [US8] 在 `DetailScreen.kt` 中添加附件列表区域（缩略图 + 查看/删除）
- [ ] T075 [P] [US8] 在 Editor/Detail 中添加附件选择器（图片选择、文件选择 Intent）
- [ ] T076 [US8] 确保删除 PasswordEntry 时级联删除附件文件和数据库记录

**检查点**: 附件存储功能完整

---

## 阶段 11: 完善与横切关注点

**目的**: 影响多个用户故事的改进

- [ ] T077 [P] 创建 `ui/screen/settings/SettingsScreen.kt` + `SettingsViewModel.kt`（整合所有设置：生物识别、锁定时间、主题、同步、导入导出）
- [ ] T078 [P] 添加 Root 设备检测和用户警告提示
- [ ] T079 [P] 实现错误处理和全局日志记录（非敏感信息）
- [ ] T080 代码审查：验证所有密码字段使用 `char[]` 处理，使用后清零
- [ ] T081 代码审查：确认所有加密路径正确使用 AES-256-GCM + Keystore
- [ ] T082 性能验证：冷启动 < 2s，列表 500 条目 60fps，加密操作 < 100ms
- [ ] T083 [P] 运行 ktlint + detekt，修复所有 error/warning
- [ ] T084 [P] 更新 AGENTS.md 和项目 README
- [ ] T085 运行 quickstart.md 中的所有测试场景验证

---

## 依赖关系与执行顺序

### 阶段依赖关系

- **设置（阶段 1）**: 无依赖 — 可立即开始
- **基础（阶段 2）**: 依赖阶段 1 完成 — 阻塞所有用户故事
- **用户故事 1（阶段 3）**: 依赖阶段 2 完成
- **用户故事 2（阶段 4）**: 依赖阶段 2 完成 + US1 的 LockScreen 和 MainActivity
- **用户故事 3（阶段 5）**: 依赖阶段 2 完成
- **用户故事 4（阶段 6）**: 依赖 US1 的列表界面
- **用户故事 5（阶段 7）**: 依赖 US1 + US2 的身份验证
- **用户故事 6（阶段 8）**: 依赖 US1 的数据模型和仓库
- **用户故事 7（阶段 9）**: 依赖 US1 的数据模型和加密服务
- **用户故事 8（阶段 10）**: 依赖 US1 的详情界面
- **完善（阶段 11）**: 依赖所有期望的用户故事完成

### 每个用户故事内部

- 模型 → 仓库 → UseCase → ViewModel → UI Screen
- [P] 标记的模型/仓库可以并行创建

---

## 并行机会

- 阶段 1 所有任务（T001-T005）可并行
- 阶段 2 中 T007/T008/T009 可并行；T011/T012/T013 可并行
- 阶段 3 中 T019/T020 可并行；T028/T029/T030/T034 可并行
- US3（阶段 5）、US4（阶段 6）、US5（阶段 7）基础完成后可并行
- US6（阶段 8）、US7（阶段 9）可并行（不同文件）
- 阶段 11 中 T077/T078/T079/T083/T084 可并行

---

## 实施策略

### 仅 MVP（用户故事 1 + 2）

1. 完成阶段 1: 设置
2. 完成阶段 2: 基础（关键 — 阻塞所有故事）
3. 完成阶段 3: 用户故事 1（基础 CRUD + 主密码）
4. 完成阶段 4: 用户故事 2（生物识别 + 自动锁定）
5. **停止并验证**: 独立测试 MVP
6. 如准备好则此为最小可用产品

### 增量交付

1. 设置 + 基础 → 基础设施就绪
2. US1 → CRUD + 主密码 → MVP 种子
3. US2 → 生物识别解锁 → 可用 MVP
4. US3+4+5 → 密码生成 + 搜索 + 自动填充 → Beta 版本
5. US6+7 → 导入导出 + 云同步 → 正式版本
6. US8 → 附件 → 完整版

### 并行团队策略

多人开发时：
1. 团队共同完成设置 + 基础
2. 基础完成后：
   - 开发人员 A: US1 + US2（核心加密 + 认证）
   - 开发人员 B: US3 + US4（生成器 + 搜索）
   - 开发人员 C: US5（自动填充）
3. 完成后并行推进 US6/US7/US8

---

## 注意事项

- [P] 任务 = 不同文件，无依赖关系
- [Story] 标签将任务映射到特定用户故事
- 每个用户故事应独立可完成和可测试
- 安全关键代码（加密、认证）需仔细审查
- 在每个任务或逻辑组后提交
- 在任何检查点停止以独立验证故事
- 数据库迁移策略：首次发布使用 destructive migration，后续使用 proper migration
