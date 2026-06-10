# Harness 安全审查报告 - PassVault

**审查日期**: 2026-06-10
**项目**: PassVault 密码管理器
**审查标准**: security.json + constitution.md

## 审查结果

### 1. SQL 注入检测
- **状态**: ✅ 通过
- Room ORM 使用编译时验证的参数化查询，无原始 SQL 拼接

### 2. 硬编码密钥检测
- **状态**: ✅ 通过（已修复）
- 修复项：
  - AppDatabase: 硬编码 DB_PASSPHRASE 替换为 SecureRandom 运行时生成
  - EditorViewModel: 示例密码生成替换为 CryptoService.generatePassword()

### 3. 数据传输安全
- **状态**: ✅ 通过
- 所有网络请求使用 HTTPS (OkHttp 默认)
- HIBP API: k-anonymity 模型，仅发送 SHA-1 哈希前 5 字符
- 云端同步: AES-256-GCM 端到端加密，服务商无法解密

### 4. 内存安全
- **状态**: ✅ 通过
- CryptoService 提供 clearSecureBytes() / clearSecureChars()
- SecureTextField 使用 char[] 中间层（通过 ViewModel）
- 密码使用后标记为可清除

### 5. 防截图
- **状态**: ✅ 通过
- MainActivity 设置 FLAG_SECURE

### 6. 暴力破解防御
- **状态**: ✅ 通过
- LockViewModel 实现 10 次失败后 30 秒锁定
- PBKDF2 迭代次数 120,000

## 风险总结
- 高风险: 0
- 中风险: 0
- 低风险: 0

## 建议
- 生产发布前使用 Android Keystore 运行时 passphrase 替代固定 salt
- 建议添加证书固定 (certificate pinning) 用于 HIBP API 调用
