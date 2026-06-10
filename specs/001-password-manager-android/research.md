# 技术研究: PassVault 密码管理器

**分支**: `001-password-manager-android` | **日期**: 2026-06-10

## 1. 加密方案

### Decision: AES-256-GCM + PBKDF2 + Android Keystore

**Rationale**: 
- AES-256-GCM 提供认证加密（AEAD），防止篡改
- PBKDF2-HMAC-SHA256 (≥100k 迭代) 从主密码派生密钥，抵御暴力破解
- Android Keystore 硬件级密钥存储（TEE/StrongBox），密钥永不离开安全硬件
- Google Tink 库封装最佳实践，减少自行实现加密的风险

**Alternatives considered**:
- bcrypt/scrypt: 内存密集型哈希但非加密算法，不适合数据加密
- 自行实现 AES: 风险高，Tink 已通过安全审计
- SQLCipher 默认加密: 数据库级别加密，但需要额外的应用层加密用于云端同步和导出

### Encryption Flow

```
用户主密码 → PBKDF2 (100k) → 主密钥 (256-bit)
主密钥 → Android Keystore (不可导出)
主密钥 → AES-256-GCM → 加密密码字段/附件
同步密码 → PBKDF2 → 同步密钥 → AES-256-GCM → 加密导出数据包
```

## 2. 数据库加密

### Decision: Room + SQLCipher

**Rationale**:
- Room 是 Android 官方推荐的 ORM
- SQLCipher 提供透明的数据库文件级 AES-256 加密
- 双重保护：SQLCipher 加密数据库文件 + 应用层加密密码字段

**Alternatives considered**:
- Realm: 闭源，许可证变化风险
- ObjectBox: 加密功能受限
- 原生 SQLite + 手动加密: 维护成本高

## 3. 生物识别

### Decision: AndroidX BiometricPrompt (API 28+)

**Rationale**:
- 官方 Jetpack 库，统一指纹/面部/虹膜 API
- 自动处理设备兼容性
- 支持 CryptoObject 绑定 Keystore 密钥到生物识别会话
- 回调机制处理成功/失败/错误

**Alternatives considered**:
- FingerprintManager (deprecated in API 28)
- 第三方库: 不必要的依赖

## 4. 自动填充框架

### Decision: Android Autofill Framework (API 26+)

**Rationale**:
- 原生 Android API，系统级集成
- 浏览器和第三方 App 均可触发
- FillRequest/FillResponse 模型清晰
- Dataset 支持单个或多个输入框填充

**Implementation considerations**:
- 必须在 AndroidManifest 中声明 `android:service` 的 AutofillService
- 用户需在系统设置中手动启用（可引导）
- 支持 `FLAG_PASSTHROUGH` 但需谨慎处理验证

## 5. 云同步

### Decision: Google Drive API + WebDAV 客户端

**Rationale**:
- Google Drive: Android 原生集成，用户已有账号，App 专属文件夹隔离
- WebDAV: 开源标准协议，支持 Nextcloud/Owncloud 自托管
- 端到端加密后数据包上传，服务商无法解密
- 同步策略：全量同步（非增量），简化冲突处理

**Alternatives considered**:
- Firebase Realtime DB: 数据由 Google 控制，非 E2EE
- Dropbox API: 额外集成，在 WebDAV 后优先级降低
- 自建服务器: MVP 阶段太重

## 6. 密码生成器

### Decision: SecureRandom + 可配置规则

**Rationale**:
- `java.security.SecureRandom` 是加密安全的 PRNG
- 自定义字符集规则：大写/小写/数字/特殊符号
- 保证每个字符类型至少出现一次（可选）
- 生成种子不可预测

## 7. Have I Been Pwned 集成

### Decision: k-anonymity 模型 + Retrofit

**Rationale**:
- HIBP API v3 使用 k-anonymity 模型：仅发送密码 SHA-1 哈希的前 5 个字符
- 服务端返回匹配的后缀列表，客户端本地比对完整哈希
- 密码哈希绝不离开设备
- Retrofit 处理 HTTP 请求

## 8. 依赖注入

### Decision: Hilt (Dagger)

**Rationale**:
- Android 官方推荐的 DI 框架
- 编译时检查，无运行时反射
- 内置 Android 组件支持（ViewModel、Service、Activity）
- 简化加密模块和数据库模块的配置管理

## 9. UI 框架

### Decision: Jetpack Compose + Material 3

**Rationale**:
- 声明式 UI，开发效率高
- Material 3 支持动态颜色和暗黑模式
- Compose Navigation 统一导航管理
- 与 ViewModel 天然集成
- Android 官方主推

## 10. 安全键盘（防键盘记录器）

### Decision: 内置安全键盘组件（可选，P4）

**Rationale**:
- 防止第三方键盘记录主密码
- Compose 自定义键盘组件
- 仅在主密码输入和密码显示时使用
- 用户可选启用
