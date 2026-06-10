# 数据模型: PassVault 密码管理器

**分支**: `001-password-manager-android` | **日期**: 2026-06-10

## 实体定义

### PasswordEntry (密码条目)

核心实体，存储单个密码凭证。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| id | String (UUID) | PK, NOT NULL | 全局唯一标识 |
| title | String | NOT NULL, 1-200 字符 | 条目标题（如 "Google"） |
| username | String | NOT NULL, 0-500 字符 | 用户名/邮箱 |
| password | ByteArray | NOT NULL | AES-256-GCM 加密的密码 |
| password_nonce | ByteArray | NOT NULL | AES-GCM 12字节 nonce |
| url | String | NULLABLE, 0-2048 字符 | 关联网址 |
| notes | ByteArray | NULLABLE | 加密的备注信息 |
| notes_nonce | ByteArray | NULLABLE | 备注的 nonce |
| category_id | String | FK → Category.id | 关联分类 |
| icon_url | String | NULLABLE | 网站 favicon 或自定义图标 |
| favorite | Boolean | DEFAULT false | 是否收藏 |
| created_at | Long | NOT NULL | 创建时间戳 (epoch millis) |
| updated_at | Long | NOT NULL | 更新时间戳 (epoch millis) |

**验证规则**:
- `title` 不能为空，长度 1-200
- `username` 长度 ≤ 500
- `url` 如提供，必须格式合法（可为空）
- `password` 解密后长度 ≥ 1

### Category (分类)

分类用于组织密码条目。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| id | String (UUID) | PK, NOT NULL | 全局唯一标识 |
| name | String | NOT NULL, 1-100 字符, UNIQUE | 分类名称 |
| sort_order | Int | DEFAULT 0 | 排序顺序 |

**验证规则**:
- `name` 不能为空，长度 1-100，不能重复
- 预设分类："社交媒体"、"银行"、"工作"、"邮箱"、"购物"、"其他"

### Attachment (附件)

密码条目关联的加密文件。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| id | String (UUID) | PK, NOT NULL | 全局唯一标识 |
| entry_id | String | FK → PasswordEntry.id, ON DELETE CASCADE | 关联条目 |
| file_name | String | NOT NULL | 原始文件名 |
| encrypted_path | String | NOT NULL | 加密文件存储路径 |
| mime_type | String | NULLABLE | MIME 类型 |
| file_size | Long | NOT NULL | 文件大小 (bytes) |
| thumbnail_path | String | NULLABLE | 缩略图路径（图片类型） |
| created_at | Long | NOT NULL | 创建时间戳 |

**验证规则**:
- `file_size` ≤ 10MB（单文件限制）
- 每个条目最多 10 个附件
- 删除条目时级联删除附件文件

### SyncConfig (同步配置)

用户同步设置的持久化。

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| id | Int | PK, AUTO | 单例记录 |
| sync_backend | String | DEFAULT "NONE" | 后端类型: NONE / GOOGLE_DRIVE / WEBDAV |
| sync_password_hash | ByteArray | NOT NULL | PBKDF2 派生的同步密钥哈希 |
| sync_password_salt | ByteArray | NOT NULL | 哈希盐值 |
| webdav_url | String | NULLABLE | WebDAV 服务器 URL |
| last_sync_at | Long | NULLABLE | 上次同步时间戳 |
| sync_enabled | Boolean | DEFAULT false | 是否启用同步 |

### AppPreferences (应用配置)

用户偏好设置（使用 EncryptedSharedPreferences）。

| 键 | 类型 | 默认值 | 说明 |
|------|------|------|------|
| lock_timeout | Int | 0 | 自动锁定时间（分钟）：0=立即, 1, 5 |
| biometric_enabled | Boolean | false | 是否启用生物识别 |
| theme_mode | String | "SYSTEM" | 主题：LIGHT / DARK / SYSTEM |
| last_unlock_at | Long | 0 | 上次解锁时间戳 |
| failed_attempts | Int | 0 | 当前失败尝试次数 |
| first_launch | Boolean | true | 是否首次启动 |

## 关系

```
Category (1) ──< (N) PasswordEntry
PasswordEntry (1) ──< (N) Attachment
SyncConfig (1: 单例)
AppPreferences (1: 单例，非 Room)
```

## 状态转换

### PasswordEntry 生命周期

```
[新建] ── 保存 ──> [正常]
[正常] ── 编辑 ──> [正常]（更新 updated_at）
[正常] ── 删除 ──> [删除]（软删除或硬删除）
```

### App 锁定状态

```
[已解锁] ── 超时/退后台 ──> [已锁定]
[已锁定] ── 主密码/生物识别 ──> [已解锁]
[已锁定] ── 10 次失败 ──> [安全锁定]（需清除数据恢复）
```

### 同步状态

```
[未配置] ── 设置后端 ──> [待同步]
[待同步] ── 触发同步 ──> [同步中]
[同步中] ── 成功 ──> [已同步] ── 本地修改 ──> [待同步]
[同步中] ── 失败 ──> [错误] ── 重试 ──> [待同步]
[同步中] ── 冲突 ──> [冲突待解决] ── 用户选择 ──> [待同步]
```

## 索引策略

```sql
-- 快速搜索
CREATE INDEX idx_entry_title ON password_entries(title);
CREATE INDEX idx_entry_username ON password_entries(username);
CREATE INDEX idx_entry_url ON password_entries(url);

-- 分类筛选
CREATE INDEX idx_entry_category ON password_entries(category_id);

-- 收藏筛选
CREATE INDEX idx_entry_favorite ON password_entries(favorite);

-- 附件查询
CREATE INDEX idx_attachment_entry ON attachments(entry_id);

-- 全文搜索 (FTS 可选扩展)
CREATE VIRTUAL TABLE IF NOT EXISTS entries_fts USING fts4(
    content="password_entries",
    title, username, url
);
```
