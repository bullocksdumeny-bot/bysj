# 可复现实验输入与结果

`requirements.jsonl` 是匿名需求输入集，不是实验结果。运行 `deploy/measure-experiments.ps1` 才会访问实际服务并写入 `performance-results.csv`；服务不可用时脚本保留失败记录，不生成估计值。实验报告只能引用实际生成的 CSV/JSONL 文件。
