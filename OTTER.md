# Otter 支持说明

本仓库是 [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid) 的 fork，在原有协议之外增加了
[Otter Proxy](https://github.com/goldsonhwy/otter-proxy)（`otter://`）支持。

## 实现方式

Otter 使用自定义的 TLS 1.3 + QUIC 分帧协议，没有在 sing-box 中重写，而是复用 NekoBox 已有的
“外部可执行程序 + 本地 SOCKS”机制：

1. `otter-proxy` 的 `otter-client` 交叉编译为 `aarch64-linux-android`，以
   `app/src/main/jniLibs/arm64-v8a/libotter.so` 的形式随 APK 打包
   （Android 只允许从 `nativeLibraryDir` 执行 `lib*.so`）。
2. 新增节点类型 `TYPE_OTTER`。启用该节点时，sing-box 生成一个指向
   `127.0.0.1:<随机端口>` 的 SOCKS 出站。
3. 外部进程的 socket 不受 VpnService 保护，如果 `otter-client` 直接连接服务器地址，
   它的流量会再次进入我们自己的 TUN，形成代理回环（表现为“已连接但完全没网”）。
   因此 Otter 走 NekoBox 的外部插件映射机制（`canMapping() = true`）：sing-box 额外
   监听一个 `127.0.0.1:<映射端口>` 的 dokodemo-door 入站，把流量交给受保护的
   `direct` 出站发往真实服务器。
4. `BoxInstance` 把链接中的 `server` 改写为 `127.0.0.1:<映射端口>`（SNI 与固定证书
   保持不变），再启动
   `libotter.so connect "<改写后的链接>" -o <cache>/otter_xxx.toml --socks 127.0.0.1:<端口> --disable-quic`。
   `otter-client` 会在配置旁写入固定的服务端证书（`otter_xxx.crt`）并监听本地混合
   SOCKS5/HTTP 代理。
5. 映射入站只支持 TCP，所以应用内固定使用 TCP/TLS 承载（UDP 走 TCP 回退）。

## 使用

1. 安装 `Y-box-1.4.3-ybox-arm64-v8a.apk`（仅 arm64-v8a）。
   applicationId 为 `moe.ybox`，可与官方 NekoBox（`moe.nb4a`）同时安装、互不影响。
2. 新建配置 → **Otter**。
3. 粘贴 `otter-server setup` 输出的 `otter://...` 链接（可从剪贴板一键导入）。
4. 保存并连接（应用内固定走 TCP/TLS 承载，无需手动设置）。
5. 如果仍然连不通，请在应用内查看日志，过滤 `[libotter.so]`，那里会打印客户端
   自己的错误信息（证书、握手、端口占用等）。

## 构建

仅支持 arm64-v8a。除常规 Android 构建环境外，还需要：

```bash
rustup target add aarch64-linux-android
# NDK 25.0.8775105，参考 .cargo 配置或环境变量：
# CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=<ndk>/toolchains/llvm/prebuilt/<host>/bin/aarch64-linux-android21-clang
cargo build --release --target aarch64-linux-android --bin otter-client
llvm-strip --strip-all target/aarch64-linux-android/release/otter-client
cp target/aarch64-linux-android/release/otter-client \
   app/src/main/jniLibs/arm64-v8a/libotter.so
```

`libcore.aar` 由 `libcore/` 目录使用 `gomobile-matsuri` 生成到 `app/libs/libcore.aar`，
然后执行：

```bash
./gradlew app:assembleOssRelease
```

签名密钥为仓库根目录的 `release.keystore`，口令只保存在本机的 `local.properties`
（`KEYSTORE_PASS` / `ALIAS_NAME` / `ALIAS_PASS`，已被 git 忽略）。
