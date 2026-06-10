#!/usr/bin/env python3
"""PassVault 业务逻辑综合测试套件

验证 CryptoService, PasswordEntry, PasswordRepository, HealthCheck,
CSV 导入导出, SyncDataPack, PasswordStrength 及边界情况。

使用纯 Python 标准库实现。AES-256-GCM 通过 hashlib 模拟接口逻辑。
"""
import hashlib
import os
import json
import secrets
import sys
import time
import unittest
import string
import hmac
import struct
from typing import List, Optional, Dict

# =============================================================================
# 业务逻辑实现（从 Kotlin 源码翻译为 Python）
# =============================================================================

class PasswordStrength:
    WEAK = "WEAK"
    FAIR = "FAIR"
    STRONG = "STRONG"
    VERY_STRONG = "VERY_STRONG"


class DuplicateEntryInfo:
    def __init__(self, entry_id: str, title: str):
        self.entry_id = entry_id
        self.title = title

    def __eq__(self, other):
        return self.entry_id == other.entry_id and self.title == other.title

    def __repr__(self):
        return f"DuplicateEntryInfo({self.entry_id!r}, {self.title!r})"


class DuplicateGroup:
    def __init__(self, password_hash: str, entries: List[DuplicateEntryInfo]):
        self.password_hash = password_hash
        self.entries = entries

    def __eq__(self, other):
        return self.password_hash == other.password_hash and self.entries == other.entries


class WeakPasswordEntry:
    def __init__(self, entry_id: str, title: str, reason: str):
        self.entry_id = entry_id
        self.title = title
        self.reason = reason

    def __eq__(self, other):
        return (self.entry_id == other.entry_id and
                self.title == other.title and
                self.reason == other.reason)


class HealthReport:
    def __init__(self, total_entries: int, weak_passwords: List[WeakPasswordEntry],
                 duplicate_passwords: List[DuplicateGroup],
                 breached_passwords: Optional[List] = None):
        self.total_entries = total_entries
        self.weak_passwords = weak_passwords
        self.duplicate_passwords = duplicate_passwords
        self.breached_passwords = breached_passwords or []
        self.generated_at = int(time.time() * 1000)


class PasswordEntry:
    """域模型，对应 Kotlin data class PasswordEntry"""
    def __init__(self, id: str, title: str, username: str, password: str,
                 url: str = "", notes: str = "", category_id: str = None,
                 category_name: str = None, icon_url: str = None,
                 favorite: bool = False, created_at: int = None,
                 updated_at: int = None):
        self.id = id
        self.title = title
        self.username = username
        self.password = password      # 解密后的明文密码
        self.url = url
        self.notes = notes
        self.category_id = category_id
        self.category_name = category_name
        self.icon_url = icon_url
        self.favorite = favorite
        now = int(time.time() * 1000)
        self.created_at = created_at or now
        self.updated_at = updated_at or now

    def __repr__(self):
        return f"PasswordEntry({self.id}, {self.title})"

    def to_dict(self):
        return {
            "id": self.id,
            "title": self.title,
            "username": self.username,
            "password": self.password,
            "url": self.url,
            "notes": self.notes,
            "categoryId": self.category_id,
            "categoryName": self.category_name,
            "iconUrl": self.icon_url,
            "favorite": self.favorite,
            "createdAt": self.created_at,
            "updatedAt": self.updated_at,
        }


class PasswordEntryEntity:
    """数据库实体，对应 Kotlin PasswordEntryEntity"""
    def __init__(self, id: str, title: str, username: str,
                 password: bytes, password_nonce: bytes,
                 url: str = None, notes: bytes = None,
                 notes_nonce: bytes = None, category_id: str = None,
                 icon_url: str = None, favorite: bool = False,
                 created_at: int = None, updated_at: int = None):
        self.id = id
        self.title = title
        self.username = username
        self.password = password          # 加密后的字节
        self.password_nonce = password_nonce
        self.url = url
        self.notes = notes
        self.notes_nonce = notes_nonce
        self.category_id = category_id
        self.icon_url = icon_url
        self.favorite = favorite
        now = int(time.time() * 1000)
        self.created_at = created_at or now
        self.updated_at = updated_at or now

    def __repr__(self):
        return f"PasswordEntryEntity({self.id}, {self.title})"


class SyncEntry:
    def __init__(self, id: str, title: str, username: str, password: str,
                 password_nonce: str, url: str = None, notes: str = None,
                 notes_nonce: str = None, category_id: str = None,
                 favorite: bool = False, updated_at: int = 0):
        self.id = id
        self.title = title
        self.username = username
        self.password = password
        self.password_nonce = password_nonce
        self.url = url
        self.notes = notes
        self.notes_nonce = notes_nonce
        self.category_id = category_id
        self.favorite = favorite
        self.updated_at = updated_at

    def to_dict(self):
        return {
            "id": self.id,
            "title": self.title,
            "username": self.username,
            "password": self.password,
            "password_nonce": self.password_nonce,
            "url": self.url,
            "notes": self.notes,
            "notes_nonce": self.notes_nonce,
            "category_id": self.category_id,
            "favorite": self.favorite,
            "updated_at": self.updated_at,
        }

    @staticmethod
    def from_dict(d: dict):
        return SyncEntry(
            id=d.get("id", ""),
            title=d.get("title", ""),
            username=d.get("username", ""),
            password=d.get("password", ""),
            password_nonce=d.get("password_nonce", ""),
            url=d.get("url"),
            notes=d.get("notes"),
            notes_nonce=d.get("notes_nonce"),
            category_id=d.get("category_id"),
            favorite=d.get("favorite", False),
            updated_at=d.get("updated_at", 0),
        )


class SyncCategory:
    def __init__(self, id: str, name: str, sort_order: int = 0):
        self.id = id
        self.name = name
        self.sort_order = sort_order

    def to_dict(self):
        return {"id": self.id, "name": self.name, "sort_order": self.sort_order}

    @staticmethod
    def from_dict(d: dict):
        return SyncCategory(d["id"], d["name"], d.get("sort_order", 0))


class SyncDataPack:
    def __init__(self, device_id: str, entries: List[SyncEntry],
                 categories: List[SyncCategory],
                 deleted_ids: List[str] = None,
                 version: int = 1, timestamp: int = None):
        self.version = version
        self.device_id = device_id
        self.timestamp = timestamp or int(time.time() * 1000)
        self.entries = entries
        self.categories = categories
        self.deleted_ids = deleted_ids or []

    def to_json(self) -> str:
        return json.dumps({
            "version": self.version,
            "device_id": self.device_id,
            "timestamp": self.timestamp,
            "entries": [e.to_dict() for e in self.entries],
            "categories": [c.to_dict() for c in self.categories],
            "deleted_ids": self.deleted_ids,
        }, ensure_ascii=False)

    @staticmethod
    def from_json(json_str: str) -> "SyncDataPack":
        d = json.loads(json_str)
        return SyncDataPack(
            version=d.get("version", 1),
            device_id=d.get("device_id", ""),
            timestamp=d.get("timestamp", 0),
            entries=[SyncEntry.from_dict(e) for e in d.get("entries", [])],
            categories=[SyncCategory.from_dict(c) for c in d.get("categories", [])],
            deleted_ids=d.get("deleted_ids", []),
        )


class CryptoService:
    """
    加密服务 — 对应 Kotlin CryptoService。

    - PBKDF2: 使用 hashlib.pbkdf2_hmac 真实实现
    - AES-256-GCM: 使用 hashlib 模拟加密/解密流程。
      真实产品使用 Crypto.Cipher.AES + GCM mode。
      本模拟通过 HMAC-SHA256 派生密钥流 + XOR 来演示数据流，
      同时生成认证标签来模拟 GCM 的 AEAD 语义。
    """
    PBKDF2_ITERATIONS = 120000
    KEY_LENGTH = 32        # 256 bits
    SALT_LENGTH = 32
    NONCE_LENGTH = 12

    # ---- PBKDF2 密钥派生（真实实现） ----
    def derive_key(self, password: str, salt: bytes) -> bytes:
        """使用 PBKDF2-HMAC-SHA256 派生 256-bit 密钥"""
        if isinstance(password, str):
            password = password.encode("utf-8")
        return hashlib.pbkdf2_hmac("sha256", password, salt,
                                   self.PBKDF2_ITERATIONS, self.KEY_LENGTH)

    def generate_salt(self) -> bytes:
        """生成 32 字节随机盐值"""
        return os.urandom(self.SALT_LENGTH)

    def generate_nonce(self) -> bytes:
        """生成 12 字节随机 nonce"""
        return os.urandom(self.NONCE_LENGTH)

    # ---- AES-256-GCM 模拟（通过 hashlib 演示接口逻辑） ----
    #
    # 真实实现中此处为:
    #   from Crypto.Cipher import AES
    #   cipher = AES.new(key, AES.MODE_GCM, nonce=nonce)
    #   ciphertext, tag = cipher.encrypt_and_digest(plaintext)
    #
    # 本模拟实现:
    #   1. 用 HMAC-SHA256(key, nonce + counter) 生成密钥流
    #   2. XOR 明文得到密文
    #   3. 用 HMAC-SHA256(subkey, ciphertext) 生成认证标签
    #   4. 密文 = ciphertext + tag（与 AES-GCM 输出结构一致）

    GCM_TAG_LENGTH = 16

    def _derive_keystream(self, key: bytes, nonce: bytes, length: int) -> bytes:
        """通过 HMAC-SHA256(key, nonce||counter) 生成密钥流"""
        keystream = b""
        counter = 0
        while len(keystream) < length:
            ctr = struct.pack(">Q", counter)
            block = hashlib.sha256(key + nonce + ctr).digest()
            keystream += block
            counter += 1
        return keystream[:length]

    def encrypt(self, plaintext: bytes, key: bytes, nonce: bytes) -> bytes:
        """AES-256-GCM 模拟加密: 返回 nonce + ciphertext + auth_tag

        真实 AES-GCM 中密文自带 nonce（通常预置在头部）。
        本模拟将 nonce 嵌入输出，使 encrypted_data 自包含。
        """
        keystream = self._derive_keystream(key, nonce, len(plaintext))

        # CTR-mode 风格 XOR 加密
        ciphertext = bytes(p ^ k for p, k in zip(plaintext, keystream))

        # 生成 GCM 认证标签: HMAC-SHA256(subkey, nonce + ciphertext)
        auth_subkey = hashlib.sha256(key + b"auth").digest()
        tag = hmac.new(auth_subkey, nonce + ciphertext, hashlib.sha256).digest()[:self.GCM_TAG_LENGTH]

        return nonce + ciphertext + tag

    def decrypt(self, encrypted_data: bytes, key: bytes) -> bytes:
        """AES-256-GCM 模拟解密: 验证 tag 后解密。

        encrypted_data = nonce (12) + ciphertext + auth_tag (16)
        """
        min_len = self.NONCE_LENGTH + self.GCM_TAG_LENGTH
        if len(encrypted_data) < min_len:
            raise ValueError(f"Encrypted data too short (need at least {min_len} bytes)")

        nonce = encrypted_data[:self.NONCE_LENGTH]
        ciphertext = encrypted_data[self.NONCE_LENGTH:-self.GCM_TAG_LENGTH]
        received_tag = encrypted_data[-self.GCM_TAG_LENGTH:]

        # 验证认证标签
        auth_subkey = hashlib.sha256(key + b"auth").digest()
        expected_tag = hmac.new(auth_subkey, nonce + ciphertext, hashlib.sha256).digest()[:self.GCM_TAG_LENGTH]

        if not hmac.compare_digest(received_tag, expected_tag):
            raise ValueError("Decryption failed: authentication tag mismatch")

        keystream = self._derive_keystream(key, nonce, len(ciphertext))
        return bytes(p ^ k for p, k in zip(ciphertext, keystream))

    def _decrypt_with_nonce(self, ciphertext: bytes, key: bytes, tag: bytes,
                            nonce: bytes) -> bytes:
        """使用已知 nonce 解密并验证 tag（供 Repository 层使用）"""
        auth_subkey = hashlib.sha256(key + b"auth").digest()
        expected_tag = hmac.new(auth_subkey, nonce + ciphertext, hashlib.sha256).digest()[:self.GCM_TAG_LENGTH]

        if not hmac.compare_digest(tag, expected_tag):
            raise ValueError("Decryption failed: authentication tag mismatch")

        keystream = self._derive_keystream(key, nonce, len(ciphertext))
        return bytes(p ^ k for p, k in zip(ciphertext, keystream))

    def encrypt_with_nonce(self, plaintext: bytes, key: bytes, nonce: bytes) -> bytes:
        """
        加密（实体使用，nonce 由调用方提供并单独存储）。

        返回 ciphertext + auth_tag（不含 nonce）。
        调用方需自行保管 nonce 以便后续解密。
        """
        keystream = self._derive_keystream(key, nonce, len(plaintext))
        ciphertext = bytes(p ^ k for p, k in zip(plaintext, keystream))

        auth_subkey = hashlib.sha256(key + b"auth").digest()
        tag = hmac.new(auth_subkey, nonce + ciphertext, hashlib.sha256).digest()[:self.GCM_TAG_LENGTH]

        return ciphertext + tag

    def decrypt_with_nonce(self, encrypted_data: bytes, key: bytes,
                           nonce: bytes) -> bytes:
        """
        解密（实体使用，nonce 从实体字段取出）。

        encrypted_data = ciphertext + auth_tag
        """
        if len(encrypted_data) < self.GCM_TAG_LENGTH:
            raise ValueError("Encrypted data too short")

        ciphertext = encrypted_data[:-self.GCM_TAG_LENGTH]
        received_tag = encrypted_data[-self.GCM_TAG_LENGTH:]

        # 验证认证标签
        auth_subkey = hashlib.sha256(key + b"auth").digest()
        expected_tag = hmac.new(auth_subkey, nonce + ciphertext, hashlib.sha256).digest()[:self.GCM_TAG_LENGTH]

        if not hmac.compare_digest(received_tag, expected_tag):
            raise ValueError("Decryption failed: authentication tag mismatch")

        keystream = self._derive_keystream(key, nonce, len(ciphertext))
        return bytes(p ^ k for p, k in zip(ciphertext, keystream))

    def encrypt_decrypt_roundtrip(self, plaintext: bytes, key: bytes) -> bytes:
        """完整的加密-解密往返（使用随机 nonce）"""
        nonce = self.generate_nonce()
        encrypted = self.encrypt_with_nonce(plaintext, key, nonce)
        decrypted = self.decrypt_with_nonce(encrypted, key, nonce)
        return decrypted

    def encrypt_string(self, plaintext: str, key: bytes) -> (bytes, bytes):
        """加密字符串，返回 (ciphertext+tag, nonce)"""
        nonce = self.generate_nonce()
        encrypted = self.encrypt_with_nonce(plaintext.encode("utf-8"), key, nonce)
        return encrypted, nonce

    def decrypt_string(self, encrypted_data: bytes, key: bytes,
                       nonce: bytes) -> str:
        """解密字符串"""
        decrypted = self.decrypt_with_nonce(encrypted_data, key, nonce)
        return decrypted.decode("utf-8")

    # ---- 密码强度检查 ----
    def get_password_strength(self, password: str) -> str:
        """评估密码强度，返回 WEAK/FAIR/STRONG/VERY_STRONG"""
        score = 0
        if len(password) >= 8:
            score += 1
        if len(password) >= 12:
            score += 1
        if len(password) >= 16:
            score += 1
        if any(c.isupper() for c in password):
            score += 1
        if any(c.islower() for c in password):
            score += 1
        if any(c.isdigit() for c in password):
            score += 1
        if any(not c.isalnum() for c in password):
            score += 1
        if len(password) >= 20:
            score += 1

        if score <= 2:
            return PasswordStrength.WEAK
        elif score <= 4:
            return PasswordStrength.FAIR
        elif score <= 6:
            return PasswordStrength.STRONG
        else:
            return PasswordStrength.VERY_STRONG

    # ---- 密码生成器 ----
    def generate_password(self, length: int = 16,
                          include_uppercase: bool = True,
                          include_lowercase: bool = True,
                          include_digits: bool = True,
                          include_symbols: bool = True) -> str:
        """生成随机密码，保证包含所选字符集中的至少一个字符"""
        char_pool = ""
        if include_uppercase:
            char_pool += string.ascii_uppercase
        if include_lowercase:
            char_pool += string.ascii_lowercase
        if include_digits:
            char_pool += string.digits
        if include_symbols:
            char_pool += "!@#$%^&*()_+-=[]{}|;:,.<>?"

        if not char_pool:
            return ""

        password = "".join(secrets.choice(char_pool) for _ in range(length))

        # 确保每种要求的字符类型至少出现一次
        if include_uppercase and not any(c.isupper() for c in password):
            password = password[:-1] + "A"
        if include_lowercase and not any(c.islower() for c in password):
            password = password[:-1] + "a"
        if include_digits and not any(c.isdigit() for c in password):
            password = password[:-1] + "1"
        if include_symbols and not any(not c.isalnum() for c in password):
            password = password[:-1] + "!"

        return password


class PasswordRepository:
    """
    密码仓储 — 对应 Kotlin PasswordRepository。
    使用内存字典模拟 Room DAO，完整实现 CRUD + 搜索 + 过滤。
    """
    def __init__(self, crypto_service: CryptoService):
        self._crypto = crypto_service
        self._store: Dict[str, PasswordEntryEntity] = {}
        self._cached_master_key: Optional[bytes] = None
        self._cached_salt: Optional[bytes] = None
        self._master_password_hash: Optional[str] = None
        self._master_salt_encoded: Optional[str] = None
        self._failed_attempts: int = 0

    # ---- 主密码管理 ----
    def is_master_password_set(self) -> bool:
        return self._master_password_hash is not None

    def setup_master_password(self, master_password: str, salt: bytes) -> bytes:
        key = self._crypto.derive_key(master_password, salt)
        import base64
        self._master_password_hash = base64.b64encode(key).decode()
        self._master_salt_encoded = base64.b64encode(salt).decode()
        self._cached_master_key = key
        self._cached_salt = salt
        return key

    def verify_master_password(self, password: str) -> bool:
        import base64
        if self._master_salt_encoded is None:
            return False
        salt = base64.b64decode(self._master_salt_encoded)
        derived_key = self._crypto.derive_key(password, salt)
        derived_hash = base64.b64encode(derived_key).decode()
        return derived_hash == self._master_password_hash

    def unlock(self, password: str) -> bool:
        if not self.verify_master_password(password):
            self._failed_attempts += 1
            return False
        self._failed_attempts = 0
        import base64
        salt = base64.b64decode(self._master_salt_encoded)
        self._cached_salt = salt
        self._cached_master_key = self._crypto.derive_key(password, salt)
        return True

    def lock(self):
        self._cached_master_key = None

    def is_unlocked(self) -> bool:
        return self._cached_master_key is not None

    def get_master_key(self) -> Optional[bytes]:
        return self._cached_master_key

    # ---- CRUD 操作 ----
    def get_all_passwords(self) -> List[PasswordEntry]:
        key = self._cached_master_key
        entries = []
        for entity in self._store.values():
            entry = self._entity_to_domain(entity, key)
            entries.append(entry)
        # 按 updated_at 降序
        entries.sort(key=lambda e: e.updated_at, reverse=True)
        return entries

    def get_password_by_id(self, id: str) -> Optional[PasswordEntry]:
        entity = self._store.get(id)
        if entity is None:
            return None
        return self._entity_to_domain(entity, self._cached_master_key)

    def search_passwords(self, query: str) -> List[PasswordEntry]:
        key = self._cached_master_key
        query_lower = query.lower()
        results = []
        for entity in self._store.values():
            if (query_lower in entity.title.lower() or
                    query_lower in entity.username.lower() or
                    (entity.url and query_lower in entity.url.lower())):
                results.append(self._entity_to_domain(entity, key))
        results.sort(key=lambda e: e.updated_at, reverse=True)
        return results

    def get_passwords_by_category(self, category_id: str) -> List[PasswordEntry]:
        key = self._cached_master_key
        results = []
        for entity in self._store.values():
            if entity.category_id == category_id:
                results.append(self._entity_to_domain(entity, key))
        results.sort(key=lambda e: e.updated_at, reverse=True)
        return results

    def get_favorite_passwords(self) -> List[PasswordEntry]:
        key = self._cached_master_key
        results = []
        for entity in self._store.values():
            if entity.favorite:
                results.append(self._entity_to_domain(entity, key))
        results.sort(key=lambda e: e.updated_at, reverse=True)
        return results

    def save_password(self, id: str = None, title: str = "",
                      username: str = "", password: str = "",
                      url: str = "", notes: str = "",
                      category_id: str = None,
                      favorite: bool = False):
        key = self._cached_master_key
        if key is None:
            raise RuntimeError("App is locked")

        nonce = self._crypto.generate_nonce()
        encrypted_password = self._crypto.encrypt_with_nonce(password.encode("utf-8"), key, nonce)

        notes_enc = None
        notes_nonce = None
        if notes:
            notes_nonce = self._crypto.generate_nonce()
            notes_enc = self._crypto.encrypt_with_nonce(notes.encode("utf-8"), key, notes_nonce)

        uid = id or secrets.token_hex(18)
        now = int(time.time() * 1000)

        if id and id in self._store:
            # 更新现有
            existing = self._store[id]
            entity = PasswordEntryEntity(
                id=uid,
                title=title or existing.title,
                username=username or existing.username,
                password=encrypted_password,
                password_nonce=nonce,
                url=url or existing.url,
                notes=notes_enc or existing.notes,
                notes_nonce=notes_nonce or existing.notes_nonce,
                category_id=category_id or existing.category_id,
                icon_url=existing.icon_url,
                favorite=favorite,
                created_at=existing.created_at,
                updated_at=now,
            )
        else:
            entity = PasswordEntryEntity(
                id=uid,
                title=title,
                username=username,
                password=encrypted_password,
                password_nonce=nonce,
                url=url or None,
                notes=notes_enc,
                notes_nonce=notes_nonce,
                category_id=category_id,
                favorite=favorite,
                created_at=now,
                updated_at=now,
            )

        self._store[uid] = entity

    def delete_password(self, id: str):
        self._store.pop(id, None)

    def delete_all(self):
        self._store.clear()

    def get_password_count(self) -> int:
        return len(self._store)

    def get_all_entities(self) -> List[PasswordEntryEntity]:
        return list(self._store.values())

    def _entity_to_domain(self, entity: PasswordEntryEntity,
                          key: Optional[bytes]) -> PasswordEntry:
        if key is None:
            decrypted_password = "[Locked]"
            decrypted_notes = ""
        else:
            try:
                decrypted_password = self._crypto.decrypt_with_nonce(
                    entity.password, key, entity.password_nonce
                ).decode("utf-8", errors="replace")
            except Exception:
                decrypted_password = "[Decryption Error]"

            try:
                if entity.notes:
                    decrypted_notes = self._crypto.decrypt_with_nonce(
                        entity.notes, key, entity.notes_nonce
                    ).decode("utf-8", errors="replace")
                else:
                    decrypted_notes = ""
            except Exception:
                decrypted_notes = ""

        return PasswordEntry(
            id=entity.id, title=entity.title, username=entity.username,
            password=decrypted_password, url=entity.url or "",
            notes=decrypted_notes, category_id=entity.category_id,
            icon_url=entity.icon_url, favorite=entity.favorite,
            created_at=entity.created_at, updated_at=entity.updated_at,
        )


class HealthCheckService:
    """
    健康检查服务 — 对应 Kotlin CheckHealthUseCase。
    检测弱密码、重复密码，生成健康报告。
    """
    def __init__(self, crypto_service: CryptoService,
                 password_repository: PasswordRepository):
        self._crypto = crypto_service
        self._repo = password_repository

    def check_weak_passwords(self) -> List[WeakPasswordEntry]:
        key = self._repo.get_master_key()
        if key is None:
            return []

        weak_list = []
        for entity in self._repo.get_all_entities():
            try:
                decrypted = self._crypto.decrypt_with_nonce(
                    entity.password, key, entity.password_nonce
                ).decode("utf-8")
                strength = self._crypto.get_password_strength(decrypted)
                if strength in (PasswordStrength.WEAK, PasswordStrength.FAIR):
                    if len(decrypted) < 8:
                        reason = f"密码长度不足 ({len(decrypted)} 位)"
                    elif all(c.isdigit() for c in decrypted):
                        reason = "仅包含数字"
                    elif not any(c.isupper() for c in decrypted):
                        reason = "缺少大写字母"
                    elif not any(not c.isalnum() for c in decrypted):
                        reason = "缺少特殊字符"
                    else:
                        reason = f"密码强度: {strength}"
                    weak_list.append(WeakPasswordEntry(entity.id, entity.title, reason))
            except Exception:
                pass
        return weak_list

    def check_duplicate_passwords(self) -> List[DuplicateGroup]:
        key = self._repo.get_master_key()
        if key is None:
            return []

        hash_groups: Dict[str, List[DuplicateEntryInfo]] = {}
        for entity in self._repo.get_all_entities():
            try:
                decrypted = self._crypto.decrypt_with_nonce(
                    entity.password, key, entity.password_nonce
                ).decode("utf-8")
                h = hashlib.sha1(decrypted.encode("utf-8")).hexdigest()
                hash_groups.setdefault(h, []).append(
                    DuplicateEntryInfo(entity.id, entity.title)
                )
            except Exception:
                pass

        return [DuplicateGroup(h, entries)
                for h, entries in hash_groups.items()
                if len(entries) > 1]

    def generate_full_report(self) -> HealthReport:
        weak = self.check_weak_passwords()
        dupes = self.check_duplicate_passwords()
        total = self._repo.get_password_count()
        return HealthReport(
            total_entries=total,
            weak_passwords=weak,
            duplicate_passwords=dupes,
            breached_passwords=[],
        )


class CsvService:
    """
    CSV 导入导出服务 — 对应 Kotlin ImportUseCase/ExportUseCase 的 CSV 部分。
    支持引号转义、逗号分隔、字段映射。
    """
    @staticmethod
    def parse_csv_line(line: str) -> List[str]:
        """解析一行 CSV，处理双引号转义"""
        result = []
        current = []
        in_quotes = False
        i = 0
        while i < len(line):
            ch = line[i]
            if ch == '"':
                if not in_quotes:
                    in_quotes = True
                else:
                    # 检查是否是转义引号 ""
                    if i + 1 < len(line) and line[i + 1] == '"':
                        current.append('"')
                        i += 1  # 跳过一个
                    else:
                        in_quotes = False
            elif ch == ',' and not in_quotes:
                result.append("".join(current))
                current = []
            else:
                current.append(ch)
            i += 1
        result.append("".join(current))
        return result

    @staticmethod
    def escape_csv(value: str) -> str:
        """CSV 字段转义"""
        escaped = value.replace('"', '""')
        return f'"{escaped}"'

    @staticmethod
    def generate_csv(entries: List[PasswordEntry]) -> str:
        """将 PasswordEntry 列表导出为 CSV 字符串"""
        lines = ["title,username,password,url,notes,category_id,favorite"]
        for e in entries:
            lines.append(",".join([
                CsvService.escape_csv(e.title),
                CsvService.escape_csv(e.username),
                CsvService.escape_csv(e.password),
                CsvService.escape_csv(e.url),
                CsvService.escape_csv(e.notes),
                CsvService.escape_csv(e.category_id or ""),
                str(e.favorite).lower(),
            ]))
        return "\n".join(lines) + "\n"

    @staticmethod
    def export_csv(entries: List[PasswordEntry]) -> str:
        """导出 CSV（对应 ExportUseCase）"""
        return CsvService.generate_csv(entries)

    @staticmethod
    def import_csv(csv_content: str) -> (List[dict], List[str]):
        """
        导入 CSV，返回 (parsed_rows, errors)

        每行映射为:
          {title, username, password, url, notes, category_id, favorite}
        """
        csv_stripped = csv_content.strip()
        if not csv_stripped:
            return [], ["CSV 文件为空"]

        lines = csv_stripped.split("\n")

        header = lines[0]
        parsed_rows = []
        errors = []

        for line_num, line in enumerate(lines[1:], start=2):
            if not line.strip():
                continue
            parts = CsvService.parse_csv_line(line)
            if len(parts) < 3:
                errors.append(f"第 {line_num} 行: 字段不足")
                continue

            title = parts[0].strip() if len(parts) > 0 else ""
            username = parts[1].strip() if len(parts) > 1 else ""
            password = parts[2].strip() if len(parts) > 2 else ""
            url = parts[3].strip() if len(parts) > 3 else ""
            notes = parts[4].strip() if len(parts) > 4 else ""
            category_id = parts[5].strip() if len(parts) > 5 else ""
            favorite_str = parts[6].strip().lower() if len(parts) > 6 else "false"

            if not title or not password:
                errors.append(f"第 {line_num} 行: 标题或密码为空，跳过")
                continue

            parsed_rows.append({
                "title": title,
                "username": username,
                "password": password,
                "url": url,
                "notes": notes,
                "category_id": category_id if category_id else None,
                "favorite": favorite_str == "true",
            })

        return parsed_rows, errors


# =============================================================================
# 测试套件
# =============================================================================

class TestCryptoService(unittest.TestCase):
    """测试 CryptoService — PBKDF2, 加解密, 密码强度, 密码生成"""

    def setUp(self):
        self.crypto = CryptoService()

    # ---- PBKDF2 密钥派生 ----
    def test_pbkdf2_derive_key_produces_correct_length(self):
        """PBKDF2 派生密钥应产生 32 字节（256 bits）"""
        salt = self.crypto.generate_salt()
        key = self.crypto.derive_key("MyMasterPass", salt)
        self.assertEqual(len(key), 32)
        self.assertIsInstance(key, bytes)

    def test_pbkdf2_deterministic(self):
        """相同密码和盐值应产生相同的密钥"""
        salt = os.urandom(32)
        key1 = self.crypto.derive_key("password123", salt)
        key2 = self.crypto.derive_key("password123", salt)
        self.assertEqual(key1, key2)

    def test_pbkdf2_different_password_different_key(self):
        """不同密码应产生不同的密钥"""
        salt = os.urandom(32)
        key1 = self.crypto.derive_key("password123", salt)
        key2 = self.crypto.derive_key("password456", salt)
        self.assertNotEqual(key1, key2)

    def test_pbkdf2_different_salt_different_key(self):
        """不同盐值应产生不同的密钥"""
        key1 = self.crypto.derive_key("password123", os.urandom(32))
        key2 = self.crypto.derive_key("password123", os.urandom(32))
        self.assertNotEqual(key1, key2)

    def test_pbkdf2_unicode_password(self):
        """PBKDF2 应支持 Unicode 密码"""
        salt = os.urandom(32)
        key = self.crypto.derive_key("密码😀🔑", salt)
        self.assertEqual(len(key), 32)

    def test_pbkdf2_empty_password(self):
        """PBKDF2 空密码也应产生有效密钥"""
        salt = os.urandom(32)
        key = self.crypto.derive_key("", salt)
        self.assertEqual(len(key), 32)

    # ---- Salt / Nonce 生成 ----
    def test_generate_salt_length(self):
        """盐值应为 32 字节"""
        salt = self.crypto.generate_salt()
        self.assertEqual(len(salt), 32)

    def test_generate_nonce_length(self):
        """Nonce 应为 12 字节"""
        nonce = self.crypto.generate_nonce()
        self.assertEqual(len(nonce), 12)

    def test_generate_salt_is_random(self):
        """连续生成的盐值应该不同"""
        salts = [self.crypto.generate_salt() for _ in range(10)]
        self.assertEqual(len(set(salts)), 10)

    def test_generate_nonce_is_random(self):
        """连续生成的 nonce 应该不同"""
        nonces = [self.crypto.generate_nonce() for _ in range(10)]
        self.assertEqual(len(set(nonces)), 10)

    # ---- 加密/解密模拟 ----
    def test_encrypt_decrypt_roundtrip(self):
        """加密后解密应还原原始数据"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        plaintext = b"Hello, PassVault!"
        decrypted = self.crypto.encrypt_decrypt_roundtrip(plaintext, key)
        self.assertEqual(plaintext, decrypted)

    def test_encrypt_decrypt_empty_data(self):
        """空数据加密后解密应还原"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        plaintext = b""
        decrypted = self.crypto.encrypt_decrypt_roundtrip(plaintext, key)
        self.assertEqual(plaintext, decrypted)

    def test_encrypt_decrypt_long_data(self):
        """长数据（10KB）加密后解密应还原"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        plaintext = os.urandom(10240)
        decrypted = self.crypto.encrypt_decrypt_roundtrip(plaintext, key)
        self.assertEqual(plaintext, decrypted)

    def test_encrypt_decrypt_unicode_text(self):
        """Unicode 文本加密后解密应还原"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        plaintext = "你好世界 🌍 パスワード".encode("utf-8")
        decrypted = self.crypto.encrypt_decrypt_roundtrip(plaintext, key)
        self.assertEqual(plaintext, decrypted)

    def test_encrypt_produces_different_output_with_different_nonce(self):
        """不同 nonce 应产生不同的密文"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        plaintext = b"test data"
        n1 = self.crypto.generate_nonce()
        n2 = self.crypto.generate_nonce()
        c1 = self.crypto.encrypt_with_nonce(plaintext, key, n1)
        c2 = self.crypto.encrypt_with_nonce(plaintext, key, n2)
        self.assertNotEqual(c1, c2)

    def test_encrypt_output_includes_tag(self):
        """加密输出长度应为 plaintext + GCM_TAG_LENGTH"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        plaintext = b"hello"
        nonce = self.crypto.generate_nonce()
        encrypted = self.crypto.encrypt_with_nonce(plaintext, key, nonce)
        self.assertEqual(len(encrypted), len(plaintext) + self.crypto.GCM_TAG_LENGTH)

    def test_decrypt_wrong_key_fails(self):
        """使用错误密钥解密应失败"""
        key1 = self.crypto.derive_key("pass1", self.crypto.generate_salt())
        key2 = self.crypto.derive_key("pass2", self.crypto.generate_salt())
        nonce = self.crypto.generate_nonce()
        encrypted = self.crypto.encrypt_with_nonce(b"secret", key1, nonce)
        with self.assertRaises(ValueError):
            self.crypto.decrypt_with_nonce(encrypted, key2, nonce)

    def test_decrypt_tampered_ciphertext_fails(self):
        """篡改后的密文解密应失败"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        nonce = self.crypto.generate_nonce()
        encrypted = self.crypto.encrypt_with_nonce(b"secret", key, nonce)
        tampered = bytearray(encrypted)
        tampered[0] ^= 0xFF
        with self.assertRaises(ValueError):
            self.crypto.decrypt_with_nonce(bytes(tampered), key, nonce)

    # ---- 密码强度检查 ----
    def test_password_strength_very_weak(self):
        """非常短的纯数字应为 WEAK"""
        self.assertEqual(self.crypto.get_password_strength("123"), PasswordStrength.WEAK)

    def test_password_strength_weak(self):
        """短密码应为 WEAK"""
        self.assertEqual(self.crypto.get_password_strength("abc123"), PasswordStrength.WEAK)

    def test_password_strength_fair(self):
        """8 位含大小写和数字应为 FAIR"""
        self.assertEqual(self.crypto.get_password_strength("Abc12345"), PasswordStrength.FAIR)

    def test_password_strength_strong(self):
        """12 位含大小写数字符号应为 STRONG"""
        self.assertEqual(self.crypto.get_password_strength("Abc12345!@#X"), PasswordStrength.STRONG)

    def test_password_strength_very_strong(self):
        """20 位以上完整组合应为 VERY_STRONG"""
        self.assertEqual(
            self.crypto.get_password_strength("Abc12345!@#$%Xyz" + "0" * 10),
            PasswordStrength.VERY_STRONG
        )

    def test_password_strength_all_scores(self):
        """覆盖所有评分规则"""
        c = self.crypto
        # score=1: pure lowercase with length >= 8 → WEAK
        self.assertEqual(c.get_password_strength("abcdefgh"), PasswordStrength.WEAK)
        # score=3: length>=8 + upper + lower → FAIR
        self.assertEqual(c.get_password_strength("Abcdefgh"), PasswordStrength.FAIR)
        # score=4: length>=8 + upper + lower + digit → FAIR
        self.assertEqual(c.get_password_strength("Abcdefg1"), PasswordStrength.FAIR)
        # score=5: length>=8 + upper + lower + digit + symbol → STRONG
        self.assertEqual(c.get_password_strength("Abcdef1!"), PasswordStrength.STRONG)
        # score=8: all criteria met → VERY_STRONG
        self.assertEqual(c.get_password_strength("Abcdefghij1!@#XyZ01"), PasswordStrength.VERY_STRONG)

    # ---- 密码生成 ----
    def test_generate_password_default_length(self):
        """默认生成 16 位密码"""
        pw = self.crypto.generate_password()
        self.assertEqual(len(pw), 16)

    def test_generate_password_custom_length(self):
        """自定义长度"""
        for length in [8, 20, 32, 64]:
            pw = self.crypto.generate_password(length=length)
            self.assertEqual(len(pw), length)

    def test_generate_password_contains_all_char_types(self):
        """生成的密码应包含所有要求的字符类型"""
        for _ in range(10):
            pw = self.crypto.generate_password()
            self.assertTrue(any(c.isupper() for c in pw), f"缺少大写: {pw}")
            self.assertTrue(any(c.islower() for c in pw), f"缺少小写: {pw}")
            self.assertTrue(any(c.isdigit() for c in pw), f"缺少数字: {pw}")
            self.assertTrue(any(not c.isalnum() for c in pw), f"缺少符号: {pw}")

    def test_generate_password_only_uppercase(self):
        """仅包含大写字母"""
        pw = self.crypto.generate_password(
            length=20, include_lowercase=False,
            include_digits=False, include_symbols=False
        )
        self.assertTrue(pw.isupper())
        self.assertEqual(len(pw), 20)

    def test_generate_password_only_digits(self):
        """仅包含数字"""
        pw = self.crypto.generate_password(
            length=10, include_uppercase=False,
            include_lowercase=False, include_symbols=False
        )
        self.assertTrue(pw.isdigit())
        self.assertEqual(len(pw), 10)

    def test_generate_password_only_symbols(self):
        """仅包含符号"""
        pw = self.crypto.generate_password(
            length=8, include_uppercase=False,
            include_lowercase=False, include_digits=False
        )
        self.assertTrue(all(not c.isalnum() for c in pw))

    def test_generate_password_empty_charset(self):
        """空字符集应返回空字符串"""
        pw = self.crypto.generate_password(
            include_uppercase=False, include_lowercase=False,
            include_digits=False, include_symbols=False
        )
        self.assertEqual(pw, "")

    def test_generate_password_randomness(self):
        """连续生成的密码应不相同"""
        passwords = {self.crypto.generate_password() for _ in range(50)}
        self.assertGreater(len(passwords), 40)  # 大概率几乎全部不同

    def test_generate_password_no_sequential_pattern(self):
        """不应产生明显的连续模式"""
        pw = self.crypto.generate_password(length=50)
        # 检查没有连续 8 个相同字符
        for i in range(len(pw) - 8):
            self.assertFalse(
                pw[i:i+8] == pw[i] * 8,
                f"检测到重复模式: {pw[i:i+8]}"
            )


class TestPasswordEntry(unittest.TestCase):
    """测试 PasswordEntry 域模型"""

    def test_create_entry_with_all_fields(self):
        """创建包含所有字段的条目"""
        now = int(time.time() * 1000)
        entry = PasswordEntry(
            id="abc123", title="Google", username="user@gmail.com",
            password="secret123", url="https://google.com",
            notes="Personal account", category_id="cat1",
            category_name="Email", favorite=True,
            created_at=now, updated_at=now
        )
        self.assertEqual(entry.id, "abc123")
        self.assertEqual(entry.title, "Google")
        self.assertEqual(entry.username, "user@gmail.com")
        self.assertEqual(entry.password, "secret123")
        self.assertEqual(entry.url, "https://google.com")
        self.assertEqual(entry.notes, "Personal account")
        self.assertEqual(entry.category_id, "cat1")
        self.assertEqual(entry.category_name, "Email")
        self.assertTrue(entry.favorite)

    def test_create_entry_with_minimum_fields(self):
        """最少字段创建条目"""
        entry = PasswordEntry(
            id="min1", title="GitHub", username="dev",
            password="pass"
        )
        self.assertEqual(entry.id, "min1")
        self.assertEqual(entry.title, "GitHub")
        self.assertEqual(entry.url, "")
        self.assertEqual(entry.notes, "")
        self.assertIsNone(entry.category_id)
        self.assertFalse(entry.favorite)

    def test_entry_to_dict(self):
        """to_dict 序列化"""
        entry = PasswordEntry(
            id="e1", title="Test", username="u", password="p",
            url="https://t.co", favorite=True
        )
        d = entry.to_dict()
        self.assertEqual(d["id"], "e1")
        self.assertEqual(d["title"], "Test")
        self.assertEqual(d["favorite"], True)
        self.assertIn("createdAt", d)

    def test_empty_password_entry(self):
        """空密码条目"""
        entry = PasswordEntry(id="e", title="", username="", password="")
        self.assertEqual(entry.password, "")

    def test_special_chars_in_fields(self):
        """域模型字段应存储特殊字符"""
        special = "a'b\"c,d\ne\tf\r\n\\g"
        entry = PasswordEntry(
            id="spec1", title=special, username=special,
            password=special, url=special, notes=special
        )
        self.assertEqual(entry.title, special)
        self.assertEqual(entry.password, special)
        self.assertEqual(entry.notes, special)


class TestPasswordRepository(unittest.TestCase):
    """测试 PasswordRepository CRUD 操作"""

    def setUp(self):
        self.crypto = CryptoService()
        self.repo = PasswordRepository(self.crypto)
        self.salt = self.crypto.generate_salt()
        self.master_key = self.repo.setup_master_password("master123", self.salt)

    # ---- 主密码管理 ----
    def test_setup_master_password(self):
        """初始化主密码后应标记为已设置"""
        salt = self.crypto.generate_salt()
        repo = PasswordRepository(self.crypto)
        self.assertFalse(repo.is_master_password_set())
        repo.setup_master_password("test", salt)
        self.assertTrue(repo.is_master_password_set())

    def test_verify_correct_password(self):
        """正确密码验证通过"""
        self.assertTrue(self.repo.verify_master_password("master123"))

    def test_verify_wrong_password(self):
        """错误密码验证失败"""
        self.assertFalse(self.repo.verify_master_password("wrongpass"))

    def test_unlock_with_correct_password(self):
        """正确密码解锁成功"""
        self.repo.lock()
        self.assertFalse(self.repo.is_unlocked())
        result = self.repo.unlock("master123")
        self.assertTrue(result)
        self.assertTrue(self.repo.is_unlocked())

    def test_unlock_with_wrong_password(self):
        """错误密码解锁失败"""
        self.repo.lock()
        self.assertFalse(self.repo.unlock("wrongpass"))
        self.assertFalse(self.repo.is_unlocked())

    def test_lock_clears_key(self):
        """锁定后应清除主密钥"""
        self.assertTrue(self.repo.is_unlocked())
        self.repo.lock()
        self.assertFalse(self.repo.is_unlocked())
        self.assertIsNone(self.repo.get_master_key())

    # ---- CRUD 操作 ----
    def test_save_and_retrieve_password(self):
        """保存并获取密码"""
        self.repo.save_password(
            id="entry1", title="Google", username="user",
            password="secret", url="https://google.com",
            notes="my notes"
        )
        entry = self.repo.get_password_by_id("entry1")
        self.assertIsNotNone(entry)
        self.assertEqual(entry.title, "Google")
        self.assertEqual(entry.username, "user")
        self.assertEqual(entry.password, "secret")
        self.assertEqual(entry.url, "https://google.com")
        self.assertEqual(entry.notes, "my notes")

    def test_get_all_passwords(self):
        """获取所有密码"""
        self.repo.save_password(id="a", title="A", username="a", password="a")
        self.repo.save_password(id="b", title="B", username="b", password="b")
        all_entries = self.repo.get_all_passwords()
        self.assertEqual(len(all_entries), 2)
        titles = {e.title for e in all_entries}
        self.assertIn("A", titles)
        self.assertIn("B", titles)

    def test_get_password_by_nonexistent_id(self):
        """获取不存在的 ID 返回 None"""
        self.assertIsNone(self.repo.get_password_by_id("nonexistent"))

    def test_update_password(self):
        """更新现有密码"""
        self.repo.save_password(id="u1", title="Old", username="u", password="old")
        self.repo.save_password(id="u1", title="New", username="newu",
                                 password="newp", notes="updated")
        entry = self.repo.get_password_by_id("u1")
        self.assertEqual(entry.title, "New")
        self.assertEqual(entry.username, "newu")
        self.assertEqual(entry.password, "newp")
        self.assertEqual(entry.notes, "updated")

    def test_delete_password(self):
        """删除密码"""
        self.repo.save_password(id="d1", title="X", username="x", password="x")
        self.assertEqual(self.repo.get_password_count(), 1)
        self.repo.delete_password("d1")
        self.assertEqual(self.repo.get_password_count(), 0)
        self.assertIsNone(self.repo.get_password_by_id("d1"))

    def test_delete_all(self):
        """删除所有密码"""
        for i in range(5):
            self.repo.save_password(id=f"d{i}", title=f"T{i}",
                                     username="u", password="p")
        self.assertEqual(self.repo.get_password_count(), 5)
        self.repo.delete_all()
        self.assertEqual(self.repo.get_password_count(), 0)

    def test_password_count(self):
        """密码计数正确"""
        self.assertEqual(self.repo.get_password_count(), 0)
        self.repo.save_password(id="c1", title="C", username="u", password="p")
        self.assertEqual(self.repo.get_password_count(), 1)

    def test_save_password_when_locked_raises(self):
        """锁定状态下保存密码应抛出异常"""
        self.repo.lock()
        with self.assertRaises(RuntimeError):
            self.repo.save_password(id="err", title="E", username="u", password="p")

    def test_password_encrypted_at_rest(self):
        """数据库中的密码应为密文状态"""
        self.repo.save_password(id="enc1", title="E", username="u", password="plaintext")
        entity = self.repo._store["enc1"]
        # 加密后长度 = 明文长度 + TAG_LENGTH
        self.assertEqual(len(entity.password), len("plaintext".encode()) + self.crypto.GCM_TAG_LENGTH)
        # 密文不应等于原文的字节
        self.assertNotEqual(entity.password[:9], b"plaintext")

    def test_decryption_error_is_handled(self):
        """解密错误应优雅处理（返回 [Decryption Error]）"""
        key = self.crypto.derive_key("master123", self.salt)
        # 手工写入损坏的密文
        entity = PasswordEntryEntity(
            id="err1", title="Error", username="u",
            password=b"corrupted_data_no_tag",
            password_nonce=self.crypto.generate_nonce(),
        )
        self.repo._store["err1"] = entity
        entry = self.repo.get_password_by_id("err1")
        self.assertEqual(entry.password, "[Decryption Error]")

    # ---- 搜索功能 ----
    def test_search_by_title(self):
        """按标题搜索"""
        self.repo.save_password(id="s1", title="Google Drive", username="u", password="p")
        self.repo.save_password(id="s2", title="Dropbox", username="u", password="p")
        results = self.repo.search_passwords("Google")
        self.assertEqual(len(results), 1)
        self.assertEqual(results[0].title, "Google Drive")

    def test_search_by_username(self):
        """按用户名搜索"""
        self.repo.save_password(id="s1", title="A", username="alice@mail.com", password="p")
        self.repo.save_password(id="s2", title="B", username="bob@mail.com", password="p")
        results = self.repo.search_passwords("alice")
        self.assertEqual(len(results), 1)
        self.assertEqual(results[0].username, "alice@mail.com")

    def test_search_by_url(self):
        """按 URL 搜索"""
        self.repo.save_password(id="s1", title="A", username="u", password="p", url="https://github.com")
        results = self.repo.search_passwords("github")
        self.assertEqual(len(results), 1)

    def test_search_case_insensitive(self):
        """搜索不区分大小写"""
        self.repo.save_password(id="s1", title="MyApp", username="u", password="p")
        results = self.repo.search_passwords("myapp")
        self.assertEqual(len(results), 1)

    def test_search_no_results(self):
        """无匹配搜索返回空"""
        results = self.repo.search_passwords("zzznomatch")
        self.assertEqual(len(results), 0)

    def test_search_multiple_matches(self):
        """多结果搜索"""
        for i in range(3):
            self.repo.save_password(id=f"g{i}", title=f"Google App {i}",
                                     username="u", password="p")
        results = self.repo.search_passwords("Google")
        self.assertEqual(len(results), 3)

    # ---- 分类过滤 ----
    def test_filter_by_category(self):
        """按分类过滤"""
        self.repo.save_password(id="c1", title="A", username="u", password="p", category_id="cat_a")
        self.repo.save_password(id="c2", title="B", username="u", password="p", category_id="cat_b")
        self.repo.save_password(id="c3", title="C", username="u", password="p", category_id="cat_a")
        results = self.repo.get_passwords_by_category("cat_a")
        self.assertEqual(len(results), 2)
        for r in results:
            self.assertEqual(r.category_id, "cat_a")

    def test_filter_by_category_empty(self):
        """空分类返回空列表"""
        results = self.repo.get_passwords_by_category("no_such_cat")
        self.assertEqual(len(results), 0)

    # ---- 收藏过滤 ----
    def test_filter_by_favorites(self):
        """按收藏过滤"""
        self.repo._store["f1"] = PasswordEntryEntity(
            id="f1", title="Fav1", username="u", password=b"x", password_nonce=b"n",
            favorite=True
        )
        self.repo._store["f2"] = PasswordEntryEntity(
            id="f2", title="Reg1", username="u", password=b"y", password_nonce=b"n",
            favorite=False
        )
        favs = self.repo.get_favorite_passwords()
        self.assertEqual(len(favs), 1)
        self.assertEqual(favs[0].title, "Fav1")

    def test_favorites_empty(self):
        """无收藏时返回空列表"""
        favs = self.repo.get_favorite_passwords()
        self.assertEqual(len(favs), 0)

    # ---- 锁定/解锁场景 ----
    def test_get_all_when_locked_shows_locked_status(self):
        """锁定时获取条目应返回条目（密码显示 [Locked]）"""
        # 先保存有效条目，然后锁定
        self.repo.save_password(id="lc1", title="Locked", username="u", password="secret")
        self.repo.lock()
        entries = self.repo.get_all_passwords()
        # 条目应该存在（仓储返回所有实体），但密码显示 [Locked]
        self.assertEqual(len(entries), 1)
        self.assertEqual(entries[0].password, "[Locked]")

    def test_locked_shows_locked_string(self):
        """锁定时密码字段应为 [Locked]"""
        # 设置并保存一个有效条目
        self.repo.save_password(id="lk1", title="T", username="u", password="secret")
        self.repo.lock()
        entry = self.repo.get_password_by_id("lk1")
        self.assertEqual(entry.password, "[Locked]")


class TestHealthCheck(unittest.TestCase):
    """测试健康检查 — 弱密码检测, 重复密码检测"""

    def setUp(self):
        self.crypto = CryptoService()
        self.repo = PasswordRepository(self.crypto)
        salt = self.crypto.generate_salt()
        self.repo.setup_master_password("master", salt)
        self.health = HealthCheckService(self.crypto, self.repo)

    def _add_entry(self, id: str, title: str, password: str):
        self.repo.save_password(id=id, title=title, username="u", password=password)

    def test_no_weak_passwords(self):
        """所有密码强度足够时不应报告弱密码"""
        self._add_entry("a", "Strong1", "Str0ngP@ssword!2024")
        weaknesses = self.health.check_weak_passwords()
        self.assertEqual(len(weaknesses), 0)

    def test_detect_weak_too_short(self):
        """检测过短的密码"""
        self._add_entry("a", "Short", "ab")
        weaknesses = self.health.check_weak_passwords()
        self.assertEqual(len(weaknesses), 1)
        self.assertIn("长度不足", weaknesses[0].reason)

    def test_detect_weak_digits_only(self):
        """检测纯数字密码"""
        self._add_entry("a", "Digits", "12345678")
        weaknesses = self.health.check_weak_passwords()
        self.assertEqual(len(weaknesses), 1)
        self.assertIn("仅包含数字", weaknesses[0].reason)

    def test_detect_weak_no_uppercase(self):
        """检测缺少大写字母的密码"""
        self._add_entry("a", "NoUpper", "abcdefg1!")
        weaknesses = self.health.check_weak_passwords()
        self.assertEqual(len(weaknesses), 1)
        self.assertIn("缺少大写字母", weaknesses[0].reason)

    def test_detect_weak_no_symbols(self):
        """检测缺少特殊字符的 FAIR 级别密码"""
        # "Abcdefg1": len>=8(1) + upper(1) + lower(1) + digit(1) = 4 → FAIR
        self._add_entry("a", "NoSymbol", "Abcdefg1")
        weaknesses = self.health.check_weak_passwords()
        self.assertEqual(len(weaknesses), 1)
        self.assertIn("缺少特殊字符", weaknesses[0].reason)

    def test_detect_weak_fair_password(self):
        """检测 FAIR 级别的密码"""
        # "Abcd1234": len>=8(1), len<12(0), upper(1), lower(1), digit(1), symbol(0), len<20(0) = 4 <=4 → FAIR
        self._add_entry("a", "Fair", "Abcd1234")
        weaknesses = self.health.check_weak_passwords()
        self.assertEqual(len(weaknesses), 1)

    def test_detect_multiple_weak_passwords(self):
        """检测多个弱密码"""
        self._add_entry("a", "W1", "123")
        self._add_entry("b", "W2", "short")
        self._add_entry("c", "W3", "12345678")
        weaknesses = self.health.check_weak_passwords()
        self.assertEqual(len(weaknesses), 3)

    def test_weak_reason_contains_entry_info(self):
        """弱密码报告包含条目信息"""
        self._add_entry("target", "My Weak Entry", "123")
        weaknesses = self.health.check_weak_passwords()
        self.assertEqual(weaknesses[0].entry_id, "target")
        self.assertEqual(weaknesses[0].title, "My Weak Entry")

    def test_no_duplicates(self):
        """无重复密码时应返回空"""
        self._add_entry("a", "A", "pass1")
        self._add_entry("b", "B", "pass2")
        dupes = self.health.check_duplicate_passwords()
        self.assertEqual(len(dupes), 0)

    def test_detect_duplicate_passwords(self):
        """检测重复密码"""
        self._add_entry("a", "Entry A", "same_password")
        self._add_entry("b", "Entry B", "same_password")
        self._add_entry("c", "Entry C", "same_password")
        dupes = self.health.check_duplicate_passwords()
        self.assertEqual(len(dupes), 1)
        self.assertEqual(len(dupes[0].entries), 3)

    def test_detect_multiple_duplicate_groups(self):
        """检测多组重复"""
        self._add_entry("a1", "A1", "dup1")
        self._add_entry("a2", "A2", "dup1")
        self._add_entry("b1", "B1", "dup2")
        self._add_entry("b2", "B2", "dup2")
        dupes = self.health.check_duplicate_passwords()
        self.assertEqual(len(dupes), 2)

    def test_duplicate_group_has_hash(self):
        """重复组包含密码哈希"""
        self._add_entry("a", "A", "test123")
        self._add_entry("b", "B", "test123")
        dupes = self.health.check_duplicate_passwords()
        self.assertTrue(dupes[0].password_hash)
        self.assertEqual(len(dupes[0].password_hash), 40)  # SHA1 hex = 40 chars

    def test_generate_full_report(self):
        """完整报告应包含所有统计信息"""
        self._add_entry("s", "Strong", "VeryStr0ng!2024")
        self._add_entry("w", "Weak", "123")
        self._add_entry("d1", "Dup1", "dup")
        self._add_entry("d2", "Dup2", "dup")
        report = self.health.generate_full_report()
        self.assertEqual(report.total_entries, 4)
        self.assertGreaterEqual(len(report.weak_passwords), 1)
        self.assertGreaterEqual(len(report.duplicate_passwords), 1)
        self.assertIsNotNone(report.generated_at)

    def test_health_check_when_locked(self):
        """锁定时健康检查应返回空结果"""
        self.repo.lock()
        report = self.health.generate_full_report()
        self.assertEqual(report.total_entries, 0)
        self.assertEqual(len(report.weak_passwords), 0)
        self.assertEqual(len(report.duplicate_passwords), 0)


class TestCsvService(unittest.TestCase):
    """测试 CSV 解析和导出"""

    # ---- CSV 解析 ----
    def test_parse_simple_csv_line(self):
        """解析简单 CSV 行"""
        parts = CsvService.parse_csv_line("Google,user,pass123,https://g.com,note,cat,true")
        self.assertEqual(len(parts), 7)
        self.assertEqual(parts[0], "Google")
        self.assertEqual(parts[1], "user")
        self.assertEqual(parts[2], "pass123")

    def test_parse_csv_with_quotes(self):
        """解析带引号的 CSV 行"""
        line = '"Hello, World","user",pass,url,note,,false'
        parts = CsvService.parse_csv_line(line)
        self.assertEqual(parts[0], "Hello, World")
        self.assertEqual(parts[1], "user")

    def test_parse_csv_with_escaped_quotes(self):
        """解析双引号转义"""
        line = '"He said ""hi""",user,pass,url,note,,false'
        parts = CsvService.parse_csv_line(line)
        self.assertEqual(parts[0], 'He said "hi"')
        self.assertEqual(len(parts), 7)

    def test_parse_csv_empty_fields(self):
        """解析空字段"""
        line = ",,pass,,,,"  # 大部分空
        parts = CsvService.parse_csv_line(line)
        self.assertEqual(len(parts), 7)
        # 仅 password (index 2) 有值
        self.assertEqual(parts[2], "pass")
        self.assertEqual(parts[0], "")

    def test_parse_csv_with_newline_in_quotes(self):
        """引号内的换行符应保留"""
        line = '"line1\nline2",user,pass,url,note,,false'
        parts = CsvService.parse_csv_line(line)
        self.assertEqual(parts[0], "line1\nline2")

    # ---- CSV 导出 ----
    def test_export_csv_header(self):
        """导出 CSV 应包含正确的头行"""
        entries = []
        csv = CsvService.export_csv(entries)
        self.assertTrue(csv.startswith("title,username,password,url,notes,category_id,favorite"))

    def test_export_csv_single_entry(self):
        """导出单个条目"""
        entry = PasswordEntry(id="1", title="Google", username="user@gmail.com",
                               password="secret", url="https://g.com",
                               notes="note", category_id="cat1", favorite=True)
        csv = CsvService.export_csv([entry])
        lines = csv.strip().split("\n")
        self.assertEqual(len(lines), 2)  # header + 1 data
        parts = CsvService.parse_csv_line(lines[1])
        self.assertEqual(parts[0], "Google")
        self.assertEqual(parts[2], "secret")
        self.assertEqual(parts[6], "true")  # favorite

    def test_export_csv_special_characters(self):
        """导出包含特殊字符的字段"""
        entry = PasswordEntry(id="1", title='Hello, "World"', username="u",
                               password="p,a,s,s", notes="multi\nline")
        csv = CsvService.export_csv([entry])
        lines = csv.strip().split("\n")
        parts = CsvService.parse_csv_line(lines[1])
        self.assertEqual(parts[0], 'Hello, "World"')
        self.assertEqual(parts[2], "p,a,s,s")

    def test_export_csv_multiple_entries(self):
        """导出多个条目"""
        entries = [
            PasswordEntry(id=str(i), title=f"Entry {i}", username="u",
                          password=f"pass{i}")
            for i in range(5)
        ]
        csv = CsvService.export_csv(entries)
        lines = csv.strip().split("\n")
        self.assertEqual(len(lines), 6)  # header + 5

    def test_export_csv_escapes_quotes(self):
        """导出的 CSV 使用 escape_csv 处理引号"""
        entry = PasswordEntry(id="1", title='Test "Quote"', username="u", password="p")
        csv = CsvService.export_csv([entry])
        self.assertIn('""', csv)  # 应包含转义引号

    # ---- CSV 导入 ----
    def test_import_csv_valid_data(self):
        """导入有效 CSV 数据"""
        csv = ("title,username,password,url,notes,category_id,favorite\n"
               '"Google","user@gmail.com","secret","https://g.com","note","cat1","true"\n'
               '"GitHub","dev","pass2","https://gh.com","","cat2","false"')
        rows, errors = CsvService.import_csv(csv)
        self.assertEqual(len(rows), 2)
        self.assertEqual(len(errors), 0)
        self.assertEqual(rows[0]["title"], "Google")
        self.assertEqual(rows[0]["password"], "secret")
        self.assertTrue(rows[0]["favorite"])

    def test_import_csv_empty_file(self):
        """导入空 CSV 返回错误"""
        rows, errors = CsvService.import_csv("")
        self.assertEqual(len(rows), 0)
        self.assertGreater(len(errors), 0)

    def test_import_csv_missing_fields(self):
        """缺少必要字段的行应被跳过"""
        csv = "title,username,password,url,notes,category_id,favorite\n" \
              '"OnlyTitle","","","","","","false"'
        rows, errors = CsvService.import_csv(csv)
        self.assertEqual(len(rows), 0)
        self.assertGreater(len(errors), 0)

    def test_import_csv_blank_lines_skipped(self):
        """空白行应被跳过"""
        csv = ("title,username,password,url,notes,category_id,favorite\n"
               "\n"
               '"Google","u","p","","","","false"\n'
               "\n")
        rows, errors = CsvService.import_csv(csv)
        self.assertEqual(len(rows), 1)

    def test_import_csv_with_quotes_and_commas(self):
        """导入包含引号和逗号的 CSV"""
        csv = ('title,username,password,url,notes,category_id,favorite\n'
               '"Site, Comma","u","pass,w,ord","","","","false"')
        rows, errors = CsvService.import_csv(csv)
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]["title"], "Site, Comma")
        self.assertEqual(rows[0]["password"], "pass,w,ord")

    def test_import_csv_with_escaped_quotes(self):
        """导入包含转义引号的 CSV"""
        csv = ('title,username,password,url,notes,category_id,favorite\n'
               '"He said ""hello""","u","p","","","","false"')
        rows, errors = CsvService.import_csv(csv)
        self.assertEqual(rows[0]["title"], 'He said "hello"')

    def test_import_csv_header_only(self):
        """仅包含头行的 CSV"""
        csv = "title,username,password,url,notes,category_id,favorite"
        rows, errors = CsvService.import_csv(csv)
        self.assertEqual(len(rows), 0)
        self.assertEqual(len(errors), 0)

    # ---- CSV 往返测试 ----
    def test_csv_roundtrip(self):
        """导出后导入应保持数据一致"""
        entries = [
            PasswordEntry(id="1", title="Google", username="user@gmail.com",
                          password="secret!@#", url="https://g.com",
                          notes="my notes", category_id="cat1", favorite=True),
            PasswordEntry(id="2", title='Site, LLC', username="admin",
                          password='p"a"s"s', url="", notes="",
                          category_id=None, favorite=False),
        ]
        csv = CsvService.export_csv(entries)
        rows, errors = CsvService.import_csv(csv)
        self.assertEqual(len(errors), 0)
        self.assertEqual(len(rows), 2)
        self.assertEqual(rows[0]["title"], "Google")
        self.assertEqual(rows[0]["password"], "secret!@#")
        self.assertTrue(rows[0]["favorite"])
        self.assertEqual(rows[1]["title"], "Site, LLC")
        self.assertEqual(rows[1]["password"], 'p"a"s"s')


class TestSyncDataPack(unittest.TestCase):
    """测试 SyncDataPack JSON 序列化/反序列化"""

    def test_serialize_empty_pack(self):
        """序列化空的 SyncDataPack"""
        pack = SyncDataPack(device_id="device-001", entries=[], categories=[])
        json_str = pack.to_json()
        parsed = SyncDataPack.from_json(json_str)
        self.assertEqual(parsed.device_id, "device-001")
        self.assertEqual(len(parsed.entries), 0)
        self.assertEqual(len(parsed.categories), 0)

    def test_serialize_with_entries(self):
        """序列化包含条目的 SyncDataPack"""
        entries = [
            SyncEntry(id="e1", title="Google", username="user@gmail.com",
                      password="enc_pw_b64", password_nonce="nonce_b64",
                      url="https://g.com", favorite=True, updated_at=1000),
            SyncEntry(id="e2", title="GitHub", username="dev",
                      password="enc_pw2", password_nonce="nonce2",
                      updated_at=2000),
        ]
        categories = [
            SyncCategory(id="c1", name="Work", sort_order=0),
            SyncCategory(id="c2", name="Personal", sort_order=1),
        ]
        pack = SyncDataPack(
            device_id="dev-001", entries=entries, categories=categories,
            deleted_ids=["old1", "old2"], version=2, timestamp=3000,
        )
        json_str = pack.to_json()
        parsed = SyncDataPack.from_json(json_str)

        self.assertEqual(parsed.version, 2)
        self.assertEqual(parsed.device_id, "dev-001")
        self.assertEqual(parsed.timestamp, 3000)
        self.assertEqual(len(parsed.entries), 2)
        self.assertEqual(len(parsed.categories), 2)
        self.assertEqual(len(parsed.deleted_ids), 2)
        self.assertIn("old1", parsed.deleted_ids)

        self.assertEqual(parsed.entries[0].title, "Google")
        self.assertEqual(parsed.entries[0].favorite, True)
        self.assertEqual(parsed.entries[1].title, "GitHub")
        self.assertIsNone(parsed.entries[1].url)

        self.assertEqual(parsed.categories[0].name, "Work")
        self.assertEqual(parsed.categories[1].sort_order, 1)

    def test_serialize_unicode_content(self):
        """序列化包含 Unicode 的数据"""
        entries = [
            SyncEntry(id="e1", title="パスワード", username="ユーザー",
                      password="en", password_nonce="nn",
                      notes="メモ 📝", updated_at=0),
        ]
        pack = SyncDataPack(device_id="jp-device", entries=entries, categories=[])
        json_str = pack.to_json()
        parsed = SyncDataPack.from_json(json_str)
        self.assertEqual(parsed.entries[0].title, "パスワード")
        self.assertEqual(parsed.entries[0].username, "ユーザー")
        self.assertEqual(parsed.entries[0].notes, "メモ 📝")

    def test_serialize_special_characters(self):
        """序列化包含特殊字符的数据"""
        entries = [
            SyncEntry(id="e1", title='test"quote', username="u",
                      password="en", password_nonce="nn",
                      notes="slash\\test", updated_at=0),
        ]
        pack = SyncDataPack(device_id="d", entries=entries, categories=[])
        json_str = pack.to_json()
        parsed = SyncDataPack.from_json(json_str)
        self.assertEqual(parsed.entries[0].title, 'test"quote')
        self.assertEqual(parsed.entries[0].notes, "slash\\test")

    def test_from_json_validates_types(self):
        """反序列化后字段类型正确"""
        entries = [
            SyncEntry(id="e1", title="T", username="u",
                      password="p", password_nonce="n",
                      favorite=True, updated_at=42),
        ]
        categories = [SyncCategory(id="c1", name="N", sort_order=5)]
        pack = SyncDataPack(device_id="d", entries=entries, categories=categories,
                            deleted_ids=["x"], version=3, timestamp=99)
        json_str = pack.to_json()
        parsed = SyncDataPack.from_json(json_str)

        self.assertIsInstance(parsed.version, int)
        self.assertIsInstance(parsed.timestamp, int)
        self.assertIsInstance(parsed.entries, list)
        self.assertIsInstance(parsed.entries[0].favorite, bool)
        self.assertIsInstance(parsed.categories[0].sort_order, int)
        self.assertIsInstance(parsed.deleted_ids, list)

    def test_roundtrip_preserves_all_fields(self):
        """完整往返测试保留所有字段"""
        entries = []
        for i in range(10):
            entries.append(SyncEntry(
                id=f"id-{i}", title=f"Title {i}", username=f"user{i}",
                password=f"b64pw{i}", password_nonce=f"n{i}",
                url=f"https://site{i}.com" if i % 2 == 0 else None,
                notes=f"Note {i}" if i % 3 == 0 else None,
                notes_nonce=f"nn{i}" if i % 3 == 0 else None,
                category_id=f"cat{i % 3}" if i % 5 != 0 else None,
                favorite=i % 2 == 0,
                updated_at=i * 1000,
            ))
        categories = [SyncCategory(id=f"c{i}", name=f"Cat {i}", sort_order=i)
                      for i in range(3)]
        pack = SyncDataPack(
            device_id="full-test-device",
            entries=entries, categories=categories,
            deleted_ids=[f"del-{i}" for i in range(5)],
            version=1,
            timestamp=1234567890000,
        )
        json_str = pack.to_json()
        parsed = SyncDataPack.from_json(json_str)

        self.assertEqual(parsed.device_id, pack.device_id)
        self.assertEqual(len(parsed.entries), len(pack.entries))
        self.assertEqual(len(parsed.categories), len(pack.categories))
        self.assertEqual(len(parsed.deleted_ids), len(pack.deleted_ids))

        for i, (orig, parsed_e) in enumerate(zip(entries, parsed.entries)):
            self.assertEqual(parsed_e.title, orig.title, f"Entry {i} title mismatch")
            self.assertEqual(parsed_e.username, orig.username)
            self.assertEqual(parsed_e.password, orig.password)
            self.assertEqual(parsed_e.url, orig.url)
            self.assertEqual(parsed_e.notes, orig.notes)
            self.assertEqual(parsed_e.favorite, orig.favorite)
            self.assertEqual(parsed_e.updated_at, orig.updated_at)


class TestPasswordStrength(unittest.TestCase):
    """全面测试 PasswordStrength 分类"""

    def test_weak_boundary(self):
        """WEAK 边界值测试"""
        c = self.crypto()
        # score=0: 空字符串
        self.assertEqual(c.get_password_strength(""), PasswordStrength.WEAK)
        # score=1: 仅小写 (lower=1)
        self.assertEqual(c.get_password_strength("a"), PasswordStrength.WEAK)
        # score=2: len>=8(1) + lower(1) = 2 → WEAK
        self.assertEqual(c.get_password_strength("abcdefgh"), PasswordStrength.WEAK)

    def test_fair_boundary(self):
        """FAIR 边界值测试"""
        c = self.crypto()
        # score=3: len>=8(1) + upper(1) + lower(1) = 3 → FAIR
        self.assertEqual(c.get_password_strength("Abcdefgh"), PasswordStrength.FAIR)
        # score=4: len>=8(1) + upper(1) + lower(1) + digit(1) = 4 → FAIR
        self.assertEqual(c.get_password_strength("Abcdefg1"), PasswordStrength.FAIR)

    def test_score_calculation(self):
        """详细评分计算验证"""
        c = self.crypto()
        # "a": score = lower(1) = 1 → WEAK
        self.assertEqual(c.get_password_strength("a"), PasswordStrength.WEAK)
        # "abcdefgh": len>=8(1) + lower(1) = 2 → WEAK
        self.assertEqual(c.get_password_strength("abcdefgh"), PasswordStrength.WEAK)
        # "Abcdefgh": len>=8(1) + upper(1) + lower(1) = 3 → FAIR
        self.assertEqual(c.get_password_strength("Abcdefgh"), PasswordStrength.FAIR)
        # "Abcdefg1": len>=8(1) + upper(1) + lower(1) + digit(1) = 4 → FAIR
        self.assertEqual(c.get_password_strength("Abcdefg1"), PasswordStrength.FAIR)
        # "Abcdef1!": len>=8(1) + upper(1) + lower(1) + digit(1) + symbol(1) = 5 → STRONG
        self.assertEqual(c.get_password_strength("Abcdef1!"), PasswordStrength.STRONG)

    def test_very_strong_threshold(self):
        """VERY_STRONG 阈值测试"""
        c = self.crypto()
        # 16 chars all types: len>=8(1)+len>=12(1)+len>=16(1)+upper+lower+digit+symbol = 7 → VERY_STRONG
        self.assertEqual(c.get_password_strength("Abcdefgh12!@#$%^"), PasswordStrength.VERY_STRONG)
        # 20 chars all types: score = 8 → VERY_STRONG
        self.assertEqual(c.get_password_strength("Abcdefgh12!@#$%^zX9!"), PasswordStrength.VERY_STRONG)

    def test_all_uppercase_only(self):
        """全大写无数字无符号"""
        c = self.crypto()
        self.assertEqual(c.get_password_strength("ABCDEFGH"), PasswordStrength.WEAK)
        self.assertEqual(c.get_password_strength("ABCDEFGHIJKL"), PasswordStrength.FAIR)

    def test_all_lowercase_only(self):
        """全小写"""
        c = self.crypto()
        self.assertEqual(c.get_password_strength("abcdefgh"), PasswordStrength.WEAK)

    def test_all_digits_only(self):
        """全数字"""
        c = self.crypto()
        self.assertEqual(c.get_password_strength("12345678"), PasswordStrength.WEAK)

    def test_all_symbols_only(self):
        """全符号"""
        c = self.crypto()
        self.assertEqual(c.get_password_strength("!@#$%^&*"), PasswordStrength.WEAK)

    def test_mixed_case_only(self):
        """仅大小写混合"""
        c = self.crypto()
        # "AbcdefghIJKL": 12 chars, upper(1), lower(1) → score = 1+1+0+1+1+0+0+0 = 4 → FAIR
        self.assertEqual(c.get_password_strength("AbcdefghIJKL"), PasswordStrength.FAIR)

    def crypto(self):
        return CryptoService()

    def test_edge_score_2(self):
        """正好 score=2 边界"""
        c = self.crypto()
        # "abcdefgh": len>=8(1), lower(1) → score=2 → WEAK
        self.assertEqual(c.get_password_strength("abcdefgh"), PasswordStrength.WEAK)

    def test_edge_score_5(self):
        """正好 score=5 边界"""
        c = self.crypto()
        # "Abcdefg1!": len>=8(1), upper(1), lower(1), digit(1), symbol(1) → score=5 → STRONG
        self.assertEqual(c.get_password_strength("Abcdefg1!"), PasswordStrength.STRONG)

    def test_edge_score_7(self):
        """正好 score=7 边界"""
        c = self.crypto()
        # 20 chars all types: len>=8(1), len>=12(1), len>=16(1), upper(1), lower(1), digit(1), symbol(1), len>=20(1) = 8 → VERY_STRONG
        self.assertEqual(c.get_password_strength("Abcdefghijk123!@#xx"), PasswordStrength.VERY_STRONG)


class TestEdgeCases(unittest.TestCase):
    """边界情况和边缘场景测试"""

    def setUp(self):
        self.crypto = CryptoService()

    def test_empty_database(self):
        """空数据库不应崩溃"""
        repo = PasswordRepository(self.crypto)
        self.assertEqual(repo.get_password_count(), 0)
        self.assertEqual(len(repo.get_all_passwords()), 0)
        self.assertEqual(len(repo.search_passwords("anything")), 0)
        self.assertEqual(len(repo.get_favorite_passwords()), 0)

    def test_special_characters_password(self):
        """密码中包含各种特殊字符"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        specials = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
        ciphertext, nonce = self.crypto.encrypt_string(specials, key)
        decrypted = self.crypto.decrypt_with_nonce(ciphertext, key, nonce).decode("utf-8")
        self.assertEqual(decrypted, specials)

    def test_unicode_password(self):
        """密码中包含 Unicode 字符"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        unicode_pw = "密碼🔐パスワード🎯∑∆∫"
        ciphertext, nonce = self.crypto.encrypt_string(unicode_pw, key)
        decrypted = self.crypto.decrypt_with_nonce(ciphertext, key, nonce).decode("utf-8")
        self.assertEqual(decrypted, unicode_pw)

    def test_long_password_encryption(self):
        """超长密码（10KB）加密/解密"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        long_pw = "X" * 10240
        ciphertext, nonce = self.crypto.encrypt_string(long_pw, key)
        decrypted = self.crypto.decrypt_with_nonce(ciphertext, key, nonce).decode("utf-8")
        self.assertEqual(decrypted, long_pw)

    def test_long_password_strength(self):
        """超长密码强度评估"""
        pw = "A" * 1000 + "b" + "1" + "!"
        # len>=8(1) + len>=12(1) + len>=16(1) + upper(1) + lower(1) + digit(1) + symbol(1) + len>=20(1) = 8
        self.assertEqual(self.crypto.get_password_strength(pw),
                         PasswordStrength.VERY_STRONG)

    def test_empty_title(self):
        """空标题的密码条目"""
        entry = PasswordEntry(id="1", title="", username="u", password="p")
        self.assertEqual(entry.title, "")

    def test_zero_length_password(self):
        """零长度密码"""
        key = self.crypto.derive_key("master", self.crypto.generate_salt())
        plaintext = b""
        decrypted = self.crypto.encrypt_decrypt_roundtrip(plaintext, key)
        self.assertEqual(plaintext, decrypted)

    def test_nonce_uniqueness_stress(self):
        """高密度 nonce 唯一性测试"""
        nonces = {self.crypto.generate_nonce() for _ in range(1000)}
        self.assertEqual(len(nonces), 1000)

    def test_repository_with_many_entries(self):
        """大量条目的仓储操作"""
        repo = PasswordRepository(self.crypto)
        salt = self.crypto.generate_salt()
        repo.setup_master_password("master", salt)

        # 批量插入
        for i in range(100):
            repo.save_password(
                id=f"id{i:04d}", title=f"Title {i:04d}",
                username=f"user{i}", password=f"pass{i:04d}",
                category_id=f"cat{i % 5}"
            )
        self.assertEqual(repo.get_password_count(), 100)

        # 搜索
        results = repo.search_passwords("Title 0050")
        self.assertEqual(len(results), 1)

        # 分类过滤
        cat_results = repo.get_passwords_by_category("cat0")
        self.assertEqual(len(cat_results), 20)  # i % 5 == 0

        # 收藏
        for i in range(0, 100, 2):
            repo._store[f"id{i:04d}"].favorite = True
        favs = repo.get_favorite_passwords()
        self.assertEqual(len(favs), 50)

        # 删除后计数
        repo.delete_password("id0000")
        self.assertEqual(repo.get_password_count(), 99)

    def test_concurrent_encrypt_different_keys(self):
        """不同密钥的加密不互相干扰"""
        key1 = self.crypto.derive_key("pass1", self.crypto.generate_salt())
        key2 = self.crypto.derive_key("pass2", self.crypto.generate_salt())
        plaintext = b"concurrent test data"

        encrypted1, n1 = self.crypto.encrypt_string("data1", key1)
        encrypted2, n2 = self.crypto.encrypt_string("data2", key2)

        # 用 key2 解密 key1 的密文应失败
        with self.assertRaises(ValueError):
            self.crypto.decrypt_with_nonce(encrypted1, key2, n1)

    def test_password_generator_minimum_length(self):
        """最小长度密码生成"""
        pw = self.crypto.generate_password(length=4)
        self.assertEqual(len(pw), 4)
        # 至少包含要求的字符类型
        self.assertTrue(any(c.isupper() for c in pw))
        self.assertTrue(any(c.isdigit() for c in pw))

    def test_password_generator_maximum_length(self):
        """大长度密码生成"""
        pw = self.crypto.generate_password(length=256)
        self.assertEqual(len(pw), 256)
        self.assertTrue(any(not c.isalnum() for c in pw))

    def test_csv_with_empty_values(self):
        """CSV 导入处理全空值"""
        csv = ("title,username,password,url,notes,category_id,favorite\n"
               '"Valid","","pass","","","","false"')
        rows, errors = CsvService.import_csv(csv)
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]["username"], "")
        self.assertEqual(rows[0]["url"], "")

    def test_sync_datapack_empty_device_id(self):
        """Device ID 可以为空"""
        pack = SyncDataPack(device_id="", entries=[], categories=[])
        json_str = pack.to_json()
        parsed = SyncDataPack.from_json(json_str)
        self.assertEqual(parsed.device_id, "")

    def test_sync_datapack_large_payload(self):
        """大规模数据包序列化"""
        entries = []
        for i in range(500):
            entries.append(SyncEntry(
                id=f"e{i}", title=f"Title {i}", username=f"user{i}@example.com",
                password="A" * 100, password_nonce="N" * 16,
                url=f"https://example.com/items/{i}" if i % 2 else None,
                notes="Some notes " * 10 if i % 3 == 0 else None,
                updated_at=i,
            ))
        pack = SyncDataPack(device_id="large-test", entries=entries, categories=[])
        json_str = pack.to_json()
        parsed = SyncDataPack.from_json(json_str)
        self.assertEqual(len(parsed.entries), 500)
        self.assertEqual(parsed.entries[499].title, "Title 499")

    def test_key_derivation_with_emoji_salt(self):
        """盐值可以包含任意字节（通过 generate_salt 模拟）"""
        salt = bytes([i for i in range(32)])  # 0-31 的字节值
        key = self.crypto.derive_key("password", salt)
        self.assertEqual(len(key), 32)


# =============================================================================
# 测试运行器
# =============================================================================

class SimpleTestRunner:
    """轻量级测试运行器，打印 PASS/FAIL 和汇总统计"""

    def __init__(self):
        self.total = 0
        self.passed = 0
        self.failed = 0
        self.errors = 0
        self.failures: List[str] = []

    def run(self, test_classes):
        print("=" * 68)
        print("  PassVault 业务逻辑综合测试套件")
        print("=" * 68)

        for cls in test_classes:
            print(f"\n{'─' * 68}")
            print(f"  {cls.__name__}")
            print(f"{'─' * 68}")

            # 查找所有 test_ 方法
            test_methods = [m for m in dir(cls)
                            if m.startswith("test_") and callable(getattr(cls, m))]

            for method_name in sorted(test_methods):
                self.total += 1
                instance = cls()
                setup_done = False

                # 获取 docstring 作为描述
                method = getattr(instance, method_name)
                doc = method.__doc__ or ""
                # 清除空白换行
                desc = " ".join(doc.split()) if doc else method_name

                try:
                    # 调用 setUp（如果存在）
                    if hasattr(instance, "setUp"):
                        instance.setUp()
                        setup_done = True

                    method()

                    self.passed += 1
                    print(f"  PASS  [{self.total:03d}] {desc[:80]}")
                except AssertionError as e:
                    self.failed += 1
                    msg = str(e) if str(e) else "assertion failed"
                    print(f"  FAIL  [{self.total:03d}] {desc[:80]}")
                    print(f"         → {msg[:100]}")
                    self.failures.append(f"{cls.__name__}.{method_name}: {msg}")
                except Exception as e:
                    self.errors += 1
                    print(f"  ERROR [{self.total:03d}] {desc[:80]}")
                    print(f"         → {type(e).__name__}: {str(e)[:100]}")
                    self.failures.append(f"{cls.__name__}.{method_name}: {type(e).__name__}: {e}")

        # 打印汇总
        print(f"\n{'═' * 68}")
        print(f"  测试汇总")
        print(f"{'═' * 68}")
        print(f"  总计:  {self.total}")
        print(f"  通过:  {self.passed}  ✓")
        if self.failed > 0:
            print(f"  失败:  {self.failed}  ✗")
        if self.errors > 0:
            print(f"  错误:  {self.errors}  ⚠")
        print(f"{'═' * 68}")

        if self.failures:
            print(f"\n  失败详情:")
            for f in self.failures:
                print(f"    - {f}")

        # 返回是否全部通过
        return self.failed == 0 and self.errors == 0


# =============================================================================
# 入口
# =============================================================================

if __name__ == "__main__":
    runner = SimpleTestRunner()
    success = runner.run([
        TestCryptoService,
        TestPasswordEntry,
        TestPasswordRepository,
        TestHealthCheck,
        TestCsvService,
        TestSyncDataPack,
        TestPasswordStrength,
        TestEdgeCases,
    ])
    sys.exit(0 if success else 1)
