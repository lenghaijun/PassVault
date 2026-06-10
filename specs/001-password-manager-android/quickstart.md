# 快速启动: PassVault 密码管理器

## 环境要求

- Android Studio Hedgehog (2023.1.1) 或更新版本
- JDK 17
- Android SDK 34 (compileSdk)
- minSdk 28 (Android 9.0)
- Kotlin 2.0+
- Gradle 8.5+

## 克隆与设置

```bash
git clone <repo-url>
cd passwordDb
```

## 项目构建

```bash
# 构建 Debug 版本
./gradlew assembleDebug

# 运行测试
./gradlew test

# 运行 instrumented 测试（需模拟器或设备）
./gradlew connectedAndroidTest

# 代码检查
./gradlew ktlintCheck detekt
```

## 本地运行

1. 在 Android Studio 中打开 `app/` 目录
2. 选择 Run → Run 'app'
3. 选择目标设备（模拟器 API 28+ 或真机）

## 首次启动流程

1. App 启动 → 显示设置主密码页面
2. 输入并确认主密码（≥8 位，含大小写+数字）
3. 可选：启用指纹/面部解锁
4. 进入空密码列表
5. 点击 "+" 添加第一个密码条目

## 测试场景

### 场景 1: 基础 CRUD
1. 添加密码条目 "Google" (user@gmail.com / MyP@ss123)
2. 验证条目出现在列表中
3. 编辑条目修改密码
4. 删除条目
5. 验证列表为空

### 场景 2: 加密验证
1. 添加 3 个密码条目
2. 通过 ADB pull 获取数据库文件
3. 确认密码字段为密文

### 场景 3: 锁定测试
1. 设置主密码并添加条目
2. 模拟退到后台（按 Home 键）
3. 等待锁定超时（或设置为立即）
4. 重新打开 App，验证显示锁定界面
5. 输入正确主密码，验证解锁并显示列表
6. 输入错误主密码多次，验证锁定延迟

### 场景 4: 搜索与分类
1. 添加 10 个不同分类的条目
2. 使用搜索框搜索标题关键词
3. 验证匹配结果正确
4. 按分类筛选，验证仅显示对应分类条目

### 场景 5: 自动填充
1. 在系统设置中启用 PassVault 自动填充
2. 添加一个网址为 twitter.com 的条目
3. 在 Chrome 中打开 twitter.com 登录页
4. 点击用户名输入框 → 验证出现自动填充建议
5. 选择建议 → 验证指纹 → 自动填充完成

## 关键依赖

```kotlin
// build.gradle.kts (app)
dependencies {
    // Compose
    implementation("androidx.compose.ui:ui:1.6.0")
    implementation("androidx.compose.material3:material3:1.2.0")
    implementation("androidx.compose.ui:ui-tooling-preview:1.6.0")

    // Room + SQLCipher
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("net.zetetic:android-database-sqlcipher:4.5.6")

    // Encryption
    implementation("com.google.crypto.tink:tink-android:1.12.0")

    // Biometric
    implementation("androidx.biometric:biometric:1.2.0-alpha05")

    // Hilt
    implementation("com.google.dagger:hilt-android:2.50")
    ksp("com.google.dagger:hilt-compiler:2.50")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    // Networking
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Drive API
    implementation("com.google.android.gms:play-services-auth:21.0.0")
    implementation("com.google.api-client:google-api-client-android:2.4.0")
    implementation("com.google.apis:google-api-services-drive:v3-rev20240310-2.0.0")
}
```

## 项目配置检查清单

- [ ] Gradle wrapper 配置完成
- [ ] compileSdk 34, minSdk 28, targetSdk 34
- [ ] ProGuard/R8 规则包含 Tink 和 SQLCipher
- [ ] AndroidManifest 声明 AutofillService
- [ ] AndroidManifest 设置 FLAG_SECURE
- [ ] .gitignore 包含 `*.keystore`, `*.jks`, `google-services.json`
- [ ] Hilt Application 类已创建
- [ ] Room 数据库版本管理策略已定义
