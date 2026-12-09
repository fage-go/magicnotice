# 一句话生成规则（内部测试）

在 Debug 包的新增配置右上角，点星形图标打开输入弹窗。生成填写现有编辑器，不入库也不触发动作；手动保存后的新规则默认关闭。普通规则与正式 Release 包的入口不变。

先匹配明确的规则语法；超出明确语法的中文表达由两份现有离线 CRF 提取条件和动作。当前只回填完整可解释的表达，外发、删除、混合或逻辑等没有完整语义支持的表达应拒绝并保留之前的编辑内容。输入不会上传。App 包名必须能在当前设备上匹配或由用户手动选择。

Debug APK 仅包含从已有内部研究包的 trigger/action CRFsuite 权重导出的两份 JSON（源码目录以 gzip 保存，Android 资源工具会还原 JSON 文件名），不包含原始样本。每个模型的 JSON 内记录源权重 SHA-256。运行时没有 Python 或联网依赖。先在 Python 标签输出与 Android 工作流上验证，再决定是否推进正式版；本版不宣称覆盖项目所有配置项。

运行 `bash tools/checks/run-one-line-rule-parser-check.sh`，可离线验常用句式、夜间范围解析和需拒绝的表达。

重新导出时，在隔离 Python 环境安装 `python-crfsuite==0.9.12`，运行 `python tools/checks/export-one-line-crf.py <试验包中的 retrain 目录>`。不需要把训练语料放入本项目。
