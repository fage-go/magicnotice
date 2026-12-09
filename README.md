# MagicNotice（通知了 / Cicada）

Android 通知管理应用。首页的通知时间旁显示该通知对应的星期。

## 构建

使用 JDK 11、Android SDK Platform 30 和 Build Tools 30.0.2 / 30.0.3。配置好本地 Android SDK 后，在仓库根目录执行：

```sh
bash ./gradlew :app:assembleZhRelease :app:assembleEnRelease
```

不要设置 `MAGICNOTICE_KEYSTORE`、`MAGICNOTICE_STORE_PASSWORD`、`MAGICNOTICE_KEY_ALIAS` 或 `MAGICNOTICE_KEY_PASSWORD`，即可生成未签名的 Release APK。GitHub Actions 会核验 APK 未签名，再将中英文版本分别保存为构建产物，不会自动发布 GitHub Release。未签名 APK 需要自行签名后才能安装。

仓库不含发布密钥或签名密码。

## 语言版本

中文 APK（`zh`）固定显示简体中文；英文 APK（`en`）固定显示英文，不跟随系统或应用语言设置。通知原文和应用名称保留原样。中文资源在中文构建中作为默认资源打包。

## 规则备份

打开「设置 → 导入/导出数据」，可通过系统文件选择器保存或选取 `.cicada-rules.json` 备份。文件只包含所选规则及其条件和动作，不包含通知历史、命中次数或本机规则 ID。**文件未加密**，可能含关键词、联系人号码或动作参数，请勿公开分享。

导入会先验证完整文件，确认后按备份顺序追加，不覆盖现有规则。所有导入规则默认关闭；请检查条件和动作，再在规则列表手动开启。文件保留导出时的开关状态供核对，不会以它自动启用规则。当前版不导入旧的 `.cicada` 加密文件；若仍需要旧文件，需先用能打开它的旧兼容版本恢复规则，再升级并导出新版备份。

## 许可

本仓库使用[PolyForm Noncommercial 1.0.0](https://polyformproject.org/licenses/noncommercial/1.0.0) 。这是一份非商业使用的源码许可。在它适用的项目中，可按条款为非商业目的使用、修改和分发；

第三方组件保留各自适用的许可和署名，见 [第三方声明](https://github.com/fage-go/magicnotice/blob/main/THIRD_PARTY_NOTICES.md)。

## 消息转发 / Notification forwarding

在「规则 → 添加响应行为 → 消息转发」选择 Webhook 或自动短信。Webhook 以 POST 发送 UTF-8 JSON，字段为 `appName`、`packageName`、`title`、`body` 和 `timestamp`（Unix 毫秒）。可添加自定义请求头，每行一个 `名称: 值`；没有独立的鉴权设置。支持 HTTP 和 HTTPS，不跟随重定向，HTTP 会明文传输。

自动短信需要系统短信权限和默认短信 SIM 卡，发送标题和正文；运营商可能按分段计费。规则预览不真的转发，规则备份不包含接口地址、请求头或手机号；导入后需重新配置接收方。自动过滤常见验证码提示，仍建议把规则限制在需要的应用和通知上。

Choose **Forward notification** when adding a rule action. Webhook POSTs the JSON fields listed above, with optional custom headers. Automatic SMS uses the default SIM and requires SMS permission. Rule previews never send, and exported backups omit forwarding destinations and headers.

## 一句话生成规则（中文版试用）

在「新增配置」右上角点击星形图标，输入一句中文指令并选择「立即生成」。识别在手机本地运行，支持部分和应用、关键词、振动、朗读或复制有关的表达。结果只回填当前编辑器；请核对、保存后再手动开启。不会生成短信或 Webhook 转发等外发动作。英文安装包暂不提供此入口。
