# RAG 召回评测说明

这个目录用于存放电商 RAG 场景的离线召回评测用例。评测的目标不是判断大模型回答写得好不好，而是判断“用户问题能不能召回到正确的知识片段”。

## 运行命令

评测模式不会启动 Web 服务，因此不会占用 `8080` 端口：

```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--app.mode=eval --eval.file=eval/ecommerce-rag-eval.jsonl --eval.report=target/eval-report.json --eval.top-k=5"
```

运行完成后会生成报告：

```text
target/eval-report.json
```

## 评测用例字段

`ecommerce-rag-eval.jsonl` 中每一行是一条 JSON 评测用例：

- `id`：用例唯一标识，方便定位是哪类问题失败。
- `query`：用户问题。
- `expectedSources`：期望命中的来源标识，适合稳定文档或固定知识片段。
- `expectedProductIds`：期望命中的商品 ID。真实业务里自增 ID 容易变化，建议少用。
- `mustMention`：召回内容必须包含的关键词。电商场景推荐优先用这个字段，例如品牌、品名、核心卖点、价格、库存等。

## 报告字段

`eval-report.json` 顶层字段含义：

- `generatedAt`：报告生成时间。
- `evalFile`：本次使用的评测用例文件。
- `totalCases`：评测用例总数。
- `recallAt3`：前 3 条召回结果中命中正确证据的比例。越高越好。
- `recallAt5`：前 5 条召回结果中命中正确证据的比例。越高越好。
- `mrrAt5`：Mean Reciprocal Rank，平均倒数排名。它不仅看有没有命中，还看正确证据排得够不够靠前。越接近 `1.0` 越好。
- `config`：本次评测使用的关键配置，例如 `topK`、`minScore`、是否开启 rerank。
- `cases`：每个问题的详细召回结果。

`cases` 中每条用例的字段含义：

- `id`：用例 ID。
- `query`：用户问题。
- `hitAt3`：正确证据是否出现在前 3 条。
- `hitAt5`：正确证据是否出现在前 5 条。
- `firstRelevantRank`：第一条正确证据的排名。`1` 最好，`0` 表示没有命中。
- `reciprocalRank`：倒数排名分。第 1 名为 `1.0`，第 2 名为 `0.5`，第 3 名为 `0.333`，未命中为 `0`。
- `retrieved`：实际召回到的片段列表。

`retrieved` 中每条召回片段的字段含义：

- `rank`：当前片段排名。
- `source`：片段来源，例如 `commerce/product/1/sku/1`。
- `content`：片段内容摘要。
- `score`：当前召回器给出的相关性分数。
- `relevant`：这条片段是否被评测规则判定为正确证据。

## 如何根据报告调参

调参时建议一次只改一个变量，然后重新生成报告对比，避免不知道到底是哪次改动生效。

- 如果 `recallAt5` 低，说明正确证据经常没有被召回。优先降低 `rag.min-score`，增大 `eval.top-k` 或 `rag.top-k`，检查 chunk 是否切得太碎或太粗，检查 embedding 是否正常写入。
- 如果 `recallAt5` 高但 `recallAt3` 低，说明能召回但排名靠后。优先开启或优化 rerank，例如设置 `rag.rerank-enabled=true`，再观察 `firstRelevantRank` 和 `mrrAt5` 是否提升。
- 如果 `recallAt3` 高但 `mrrAt5` 不高，说明正确证据常在第 2、3 名，不够靠前。重点调 rerank、关键词加权、商品业务字段权重，而不是单纯扩大 topK。
- 如果很多 case 的 `firstRelevantRank=0`，先看 `retrieved` 是否为空。如果为空，通常是 `minScore` 太高、向量未生成、数据库没有对应 chunk，或检索入口异常。
- 如果召回到了错误商品，检查 `retrieved.content` 中的关键词是否过于泛化。电商场景可以把品牌、品名、类目、价格、库存、核心卖点写入商品 RAG chunk。
- 如果 `score` 普遍偏低但内容看起来相关，可能是打分算法或 embedding 模型不适配。可以降低阈值做观察，再考虑更换 embedding 模型或增加 reranker。
- 如果 `score` 普遍偏高但结果不相关，说明当前打分区分度不足。可以增加更严格的 rerank，或者在召回后按类目、商品状态、库存、价格区间做业务过滤。

## 推荐观察顺序

1. 先看总指标：`recallAt3`、`recallAt5`、`mrrAt5`。
2. 再看失败 case：优先处理 `firstRelevantRank=0` 的问题。
3. 然后看排名问题：处理 `firstRelevantRank>3` 或排名不稳定的问题。
4. 最后看 `retrieved.content`：判断是数据质量问题、切片问题、召回参数问题，还是重排问题。

当前 demo 数据下，理想结果应该接近：

```text
recallAt3 = 1.0
recallAt5 = 1.0
mrrAt5 = 1.0
```
