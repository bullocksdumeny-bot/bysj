# 流程定义 DSL 1.0

## 1. 定位

流程 DSL 是设计态的稳定 JSON 契约，用于保存和还原管理端画布。阶段四只定义、校验、复制、预览和交换流程草稿，不创建流程实例、任务或流转记录。

DSL 只允许本文列出的结构化字段。条件没有表达式字符串，不执行 JavaScript、SpEL、SQL、Java 代码或模板脚本。

## 2. 顶层结构

```json
{
  "dslVersion": "1.0",
  "processKey": "LEAVE_APPROVAL",
  "name": "请假审批",
  "formVersionId": 12,
  "nodes": [],
  "edges": []
}
```

| 字段 | 约束 |
| --- | --- |
| `dslVersion` | 当前固定为 `1.0` |
| `processKey` | 稳定大写编码，必须与流程定义编码一致 |
| `name` | 流程显示名称，必须与流程定义名称一致 |
| `formVersionId` | 已发布且不可变的表单版本 ID |
| `nodes` | 1–200 个节点 |
| `edges` | 0–500 条有向连线 |

JSON 反序列化拒绝未知属性。未来不兼容变化必须提升 `dslVersion`，不得悄悄改变 1.0 字段含义。

## 3. 节点

```json
{
  "id": "approval_counselor",
  "type": "APPROVAL",
  "name": "辅导员审批",
  "position": { "x": 360, "y": 180 },
  "assigneeRule": {
    "type": "SPECIFIED_ROLE",
    "value": "COUNSELOR"
  },
  "timeLimitMinutes": 1440,
  "display": {
    "description": "由辅导员核实申请",
    "color": "#409EFF",
    "icon": "approval"
  }
}
```

节点类型仅支持：

- `START`：唯一开始节点。
- `APPROVAL`：人工审批，必须配置办理人规则。
- `CONDITION`：结构化条件网关，至少两条出线。
- `ACTION`：人工办理，必须配置办理人规则。
- `CC`：抄送，可选办理人规则。
- `END`：结束节点，可存在多个。

`position` 是画布左上角坐标。`display` 仅影响设计态显示，不影响未来运行语义。时限单位是分钟，当前只保存和校验，不启动计时器。

### 3.1 办理人规则

| 类型 | `value` | 含义 |
| --- | --- | --- |
| `SPECIFIED_USER` | 用户 ID 字符串 | 指定一个当前启用用户 |
| `SPECIFIED_ROLE` | 角色稳定编码 | 运行时按角色解析候选人 |
| `APPLICANT_DEPARTMENT_LEADER` | 省略 | 申请人主部门负责人 |

DSL 保存的是解析规则，不把未来任务永久简化为固定用户。运行阶段仍需调用 `AssigneeResolver`；
APPROVAL/ACTION 候选人由 `AssigneePolicy` 排除申请人本人，CC 接收者则由独立的
`CcRecipientPolicy` 处理并允许申请人本人。

## 4. 连线和条件

```json
{
  "id": "edge_amount_high",
  "sourceNodeId": "condition_amount",
  "targetNodeId": "approval_leader",
  "label": "金额较高",
  "condition": {
    "fieldKey": "amount",
    "operator": "gte",
    "value": 1000
  }
}
```

只有从 `CONDITION` 节点发出的连线可以包含 `condition`。每个条件网关必须且只能有一条
`"defaultBranch": true` 的默认分支，默认分支不得包含 `condition`；其他出线必须包含
结构化条件。其他节点的连线禁止包含条件或默认分支标记。

`fieldKey` 必须存在于 `formVersionId` 对应的表单版本。流程保存后，表单模块通过 `FormFieldReferenceQuery` 阻止删除或改名被引用的稳定键。

### 4.1 字段类型与运算符

| 表单字段类型 | 允许运算符 |
| --- | --- |
| `TEXT`、`TEXTAREA` | `eq`、`neq`、`contains` |
| `NUMBER` | `eq`、`neq`、`gt`、`gte`、`lt`、`lte` |
| `SELECT`、`RADIO` | `eq`、`neq`、`in` |
| `CHECKBOX` | `contains`、`not_contains` |
| `DATE`、`DATETIME` | `eq`、`neq`、`gt`、`gte`、`lt`、`lte` |
| `FILE` | `eq`、`neq` |
| `USER_SELECTOR`、`DEPARTMENT_SELECTOR` | `eq`、`neq` |

数值条件值必须是 JSON number；用户和部门值必须是整数；日期和日期时间使用与表单模块一致的 ISO 格式；选项值必须来自对应版本的字段选项。`in` 的值是选项数组。

## 5. 图约束

DSL 1.0 必须是有向无环图：

- 恰好一个 `START`，至少一个 `END`。
- `START` 无入线且恰好一条出线。
- `END` 至少一条入线且无出线。
- `CONDITION` 至少两条出线。
- 其他非结束节点恰好一条出线。
- 除 `START` 外所有节点必须有入线。
- 所有节点都必须从 `START` 可达，并能够到达某个 `END`。
- 禁止自环、重复节点 ID、重复连线 ID和任何有向环。

阶段四不支持并行网关、会签、任意循环和完整 BPMN。驳回、撤回是未来运行时任务操作，不通过画回边表达。

## 6. 确定性验证与发布门禁

`GET /api/v1/admin/processes/{id}/validation` 返回一次性聚合报告。每个问题包含稳定
`code`、`severity`、`objectType`、`objectId`、`message` 和可选 `suggestion`。验证由图结构、
办理人绑定和条件语义三个无 AI 规则组件组成，不会因首个问题而停止。

数值区间按开闭边界精确计算。例如 `> 3` 与 `< 3` 遗漏 `== 3`；`> 5000` 与
`>= 5000` 的交集为 `(5000, +∞)`。字段定义存在 `min`/`max` 时，还会识别超出字段域的
永假条件以及覆盖整个字段域的永真条件。

发布接口为 `POST /api/v1/admin/processes/{id}/publish`。任何 `ERROR` 都会阻断发布；
只有 `WARNING` 时，复核人必须发送 `{"confirmWarnings": true}` 明确确认。发布成功后定义
被冻结，不能原地修改。验证报告可以通过
`GET /api/v1/admin/processes/{id}/validation/export` 导出为 JSON。

## 7. 完整示例

```json
{
  "dslVersion": "1.0",
  "processKey": "LEAVE_APPROVAL",
  "name": "请假审批",
  "formVersionId": 12,
  "nodes": [
    {
      "id": "start",
      "type": "START",
      "name": "开始",
      "position": { "x": 80, "y": 180 },
      "display": { "color": "#67C23A" }
    },
    {
      "id": "condition_days",
      "type": "CONDITION",
      "name": "请假天数判断",
      "position": { "x": 300, "y": 180 },
      "display": { "color": "#E6A23C" }
    },
    {
      "id": "approval_counselor",
      "type": "APPROVAL",
      "name": "辅导员审批",
      "position": { "x": 540, "y": 80 },
      "assigneeRule": { "type": "SPECIFIED_ROLE", "value": "COUNSELOR" },
      "timeLimitMinutes": 1440,
      "display": { "color": "#409EFF" }
    },
    {
      "id": "approval_leader",
      "type": "APPROVAL",
      "name": "部门负责人审批",
      "position": { "x": 540, "y": 280 },
      "assigneeRule": { "type": "APPLICANT_DEPARTMENT_LEADER" },
      "timeLimitMinutes": 2880,
      "display": { "color": "#409EFF" }
    },
    {
      "id": "end",
      "type": "END",
      "name": "结束",
      "position": { "x": 800, "y": 180 },
      "display": { "color": "#F56C6C" }
    }
  ],
  "edges": [
    { "id": "e1", "sourceNodeId": "start", "targetNodeId": "condition_days" },
    {
      "id": "e2",
      "sourceNodeId": "condition_days",
      "targetNodeId": "approval_counselor",
      "label": "3天以内",
      "condition": { "fieldKey": "days", "operator": "lte", "value": 3 }
    },
    {
      "id": "e3",
      "sourceNodeId": "condition_days",
      "targetNodeId": "approval_leader",
      "label": "超过3天",
      "defaultBranch": true
    },
    { "id": "e4", "sourceNodeId": "approval_counselor", "targetNodeId": "end" },
    { "id": "e5", "sourceNodeId": "approval_leader", "targetNodeId": "end" }
  ]
}
```

## 8. 管理接口

- `POST /api/v1/admin/processes`：创建草稿。
- `PUT /api/v1/admin/processes/{id}`：保存草稿。
- `POST /api/v1/admin/processes/{id}/copy`：复制草稿并生成新稳定编码。
- `POST /api/v1/admin/processes/preview`：执行完整确定性校验并返回结构化报告。
- `POST /api/v1/admin/processes/import`：严格解析并导入 JSON。
- `GET /api/v1/admin/processes/{id}/export`：导出 DSL JSON。
- `GET /api/v1/admin/processes/{id}/validation`：验证已保存定义并聚合全部问题。
- `GET /api/v1/admin/processes/{id}/validation/export`：导出验证报告 JSON。
- `POST /api/v1/admin/processes/{id}/publish`：执行发布门禁并冻结定义。

创建、更新和导入始终执行 DTO、类型和未知属性约束，但允许保存尚有业务问题的草稿。
预览、验证和发布使用同一套确定性规则；发布不能绕过 ERROR 或 WARNING 人工确认门禁。
这些操作都不会产生任何运行态副作用。
