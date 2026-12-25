# haifa-workflow

基于 Flowable 的工作流引擎学习模块。

## 场景
- 员工请假申请审批流程
- 银行贷款信审流程（信审 + 风控 + 签约）
- 企业员工报销流程（发票校验、金额分级、并行审核、总经理审批、补正重提、付款超时、自动归档）

## 如何运行
- 在 IDE 中运行 `org.wrj.workflow.demo.LeaveWorkflowDemoApp`、`org.wrj.workflow.demo.LoanWorkflowDemoApp`
  或 `org.wrj.workflow.demo.ExpenseReimbursementDemoApp`
- 演示使用内存 H2 数据库，并从 `src/main/resources/processes` 部署 BPMN

## BPMN 图形设计器

在 [designer](designer/README.md) 中启动本地设计器，打开报销流程，修改布局或执行属性，再导出 BPMN 给 Flowable 演示程序运行。

## 说明
- 示例会按顺序自动完成任务，展示典型路径
- 可修改代码中的 `approved` 变量来观察拒绝路径
