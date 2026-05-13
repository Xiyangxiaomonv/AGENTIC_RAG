package com.example.rag.chat.config;

import com.example.rag.chat.agent.AgentIntent;
import com.example.rag.chat.agent.AgentRiskLevel;
import com.example.rag.chat.agent.AgentWorkflowType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "agent")
public class AgentProperties {

    private boolean enabled = true;
    private String promptVersion = "v1";
    private int maxToolCallsPerTurn = 5;
    private boolean highRiskHumanHandoff = true;
    private String defaultWorkflow = "general-support";
    private Map<String, WorkflowProperties> workflows = defaultWorkflows();
    private Map<String, ToolPolicyProperties> tools = defaultToolPolicies();
    private RiskClassifierProperties riskClassifier = new RiskClassifierProperties();
    private ApprovalProperties approval = new ApprovalProperties();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public void setPromptVersion(String promptVersion) {
        this.promptVersion = promptVersion;
    }

    public int getMaxToolCallsPerTurn() {
        return maxToolCallsPerTurn;
    }

    public void setMaxToolCallsPerTurn(int maxToolCallsPerTurn) {
        this.maxToolCallsPerTurn = maxToolCallsPerTurn;
    }

    public boolean isHighRiskHumanHandoff() {
        return highRiskHumanHandoff;
    }

    public void setHighRiskHumanHandoff(boolean highRiskHumanHandoff) {
        this.highRiskHumanHandoff = highRiskHumanHandoff;
    }

    public String getDefaultWorkflow() {
        return defaultWorkflow;
    }

    public void setDefaultWorkflow(String defaultWorkflow) {
        this.defaultWorkflow = defaultWorkflow;
    }

    public Map<String, WorkflowProperties> getWorkflows() {
        return workflows;
    }

    public void setWorkflows(Map<String, WorkflowProperties> workflows) {
        this.workflows = workflows == null || workflows.isEmpty() ? defaultWorkflows() : workflows;
    }

    public Map<String, ToolPolicyProperties> getTools() {
        return tools;
    }

    public void setTools(Map<String, ToolPolicyProperties> tools) {
        this.tools = tools == null || tools.isEmpty() ? defaultToolPolicies() : tools;
    }

    public RiskClassifierProperties getRiskClassifier() {
        return riskClassifier;
    }

    public void setRiskClassifier(RiskClassifierProperties riskClassifier) {
        this.riskClassifier = riskClassifier == null ? new RiskClassifierProperties() : riskClassifier;
    }

    public ApprovalProperties getApproval() {
        return approval;
    }

    public void setApproval(ApprovalProperties approval) {
        this.approval = approval == null ? new ApprovalProperties() : approval;
    }

    public List<WorkflowProperties> enabledWorkflowsByPriority() {
        return workflows.values().stream()
                .filter(WorkflowProperties::isEnabled)
                .sorted((left, right) -> Integer.compare(left.getPriority(), right.getPriority()))
                .toList();
    }

    public WorkflowProperties defaultWorkflowDefinition() {
        WorkflowProperties byKey = workflows.get(defaultWorkflow);
        if (byKey != null && byKey.isEnabled()) {
            return byKey;
        }
        return workflowFor(AgentWorkflowType.GENERAL_SUPPORT_WORKFLOW)
                .orElseGet(WorkflowProperties::generalSupportFallback);
    }

    public Optional<WorkflowProperties> workflowFor(AgentWorkflowType workflowType) {
        if (workflowType == null) {
            return Optional.empty();
        }
        return workflows.values().stream()
                .filter(WorkflowProperties::isEnabled)
                .filter(workflow -> workflowType == workflow.getWorkflowType())
                .findFirst();
    }

    private static Map<String, WorkflowProperties> defaultWorkflows() {
        Map<String, WorkflowProperties> defaults = new LinkedHashMap<>();
        defaults.put("high-risk-human-handoff", new WorkflowProperties(
                true,
                10,
                AgentIntent.REFUND_OR_HIGH_RISK,
                AgentRiskLevel.HIGH,
                AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW,
                true,
                list("退款", "退货", "取消订单", "赔付", "改地址", "修改地址", "支付异常", "账户异常", "账号异常"),
                list(new ToolStepProperties("human_handoff", map("reason", "识别为高危业务请求，按规则创建审批/人工处理单")))));
        defaults.put("order-query", new WorkflowProperties(
                true,
                20,
                AgentIntent.ORDER_QUERY,
                AgentRiskLevel.LOW,
                AgentWorkflowType.ORDER_QUERY_WORKFLOW,
                false,
                list("订单", "物流", "快递", "发货", "签收", "配送"),
                list(
                        new ToolStepProperties("order_lookup", Map.of()),
                        new ToolStepProperties("rag_search", map("query", "订单物流查询规则")))));
        defaults.put("user-data", new WorkflowProperties(
                true,
                30,
                AgentIntent.USER_DATA_QUERY,
                AgentRiskLevel.MEDIUM,
                AgentWorkflowType.USER_DATA_WORKFLOW,
                false,
                list("个人信息", "手机号", "会员等级", "地址", "用户信息", "账号"),
                list(
                        new ToolStepProperties("user_data_lookup", Map.of()),
                        new ToolStepProperties("rag_search", map("query", "用户资料查询隐私规则")))));
        defaults.put("shopping-guide", new WorkflowProperties(
                true,
                40,
                AgentIntent.AI_SHOPPING_GUIDE,
                AgentRiskLevel.LOW,
                AgentWorkflowType.SHOPPING_GUIDE_WORKFLOW,
                false,
                list("导购", "推荐", "怎么选", "如何选", "帮我选", "买什么", "适合", "预算", "对比", "性价比",
                        "shopping guide", "recommend"),
                list(
                        new ToolStepProperties("product_search", map("query", "{message}")),
                        new ToolStepProperties("rag_search", map("query", "{message}")))));
        defaults.put("product-qa", new WorkflowProperties(
                true,
                50,
                AgentIntent.PRODUCT_QA,
                AgentRiskLevel.LOW,
                AgentWorkflowType.PRODUCT_QA_WORKFLOW,
                false,
                list("商品", "耳机", "手机", "笔记本", "库存", "价格", "sku"),
                list(
                        new ToolStepProperties("product_search", map("query", "{message}")),
                        new ToolStepProperties("rag_search", map("query", "{message}")))));
        defaults.put("general-support", WorkflowProperties.generalSupportFallback());
        return defaults;
    }

    private static Map<String, ToolPolicyProperties> defaultToolPolicies() {
        Map<String, ToolPolicyProperties> defaults = new LinkedHashMap<>();
        defaults.put("rag_search", new ToolPolicyProperties(true, AgentRiskLevel.LOW, list(
                AgentWorkflowType.ORDER_QUERY_WORKFLOW,
                AgentWorkflowType.PRODUCT_QA_WORKFLOW,
                AgentWorkflowType.SHOPPING_GUIDE_WORKFLOW,
                AgentWorkflowType.USER_DATA_WORKFLOW,
                AgentWorkflowType.GENERAL_SUPPORT_WORKFLOW)));
        defaults.put("product_search", new ToolPolicyProperties(true, AgentRiskLevel.LOW, list(
                AgentWorkflowType.PRODUCT_QA_WORKFLOW,
                AgentWorkflowType.SHOPPING_GUIDE_WORKFLOW)));
        defaults.put("order_lookup", new ToolPolicyProperties(true, AgentRiskLevel.LOW, list(
                AgentWorkflowType.ORDER_QUERY_WORKFLOW)));
        defaults.put("user_data_lookup", new ToolPolicyProperties(true, AgentRiskLevel.MEDIUM, list(
                AgentWorkflowType.USER_DATA_WORKFLOW)));
        defaults.put("human_handoff", new ToolPolicyProperties(true, AgentRiskLevel.LOW, list(
                AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW)));
        return defaults;
    }

    @SafeVarargs
    private static <T> List<T> list(T... values) {
        return new ArrayList<>(Arrays.asList(values));
    }

    private static Map<String, Object> map(String key, Object value) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(key, value);
        return values;
    }

    public static class WorkflowProperties {
        private boolean enabled = true;
        private int priority = 100;
        private AgentIntent intent = AgentIntent.GENERAL_SUPPORT;
        private AgentRiskLevel riskLevel = AgentRiskLevel.LOW;
        private AgentWorkflowType workflowType = AgentWorkflowType.GENERAL_SUPPORT_WORKFLOW;
        private boolean humanHandoff;
        private List<String> matchAny = new ArrayList<>();
        private List<ToolStepProperties> steps = new ArrayList<>();

        public WorkflowProperties() {
        }

        public WorkflowProperties(boolean enabled,
                                  int priority,
                                  AgentIntent intent,
                                  AgentRiskLevel riskLevel,
                                  AgentWorkflowType workflowType,
                                  boolean humanHandoff,
                                  List<String> matchAny,
                                  List<ToolStepProperties> steps) {
            this.enabled = enabled;
            this.priority = priority;
            this.intent = intent;
            this.riskLevel = riskLevel;
            this.workflowType = workflowType;
            this.humanHandoff = humanHandoff;
            this.matchAny = matchAny == null ? new ArrayList<>() : matchAny;
            this.steps = steps == null ? new ArrayList<>() : steps;
        }

        public static WorkflowProperties generalSupportFallback() {
            return new WorkflowProperties(
                    true,
                    999,
                    AgentIntent.GENERAL_SUPPORT,
                    AgentRiskLevel.LOW,
                    AgentWorkflowType.GENERAL_SUPPORT_WORKFLOW,
                    false,
                    new ArrayList<>(),
                    list(new ToolStepProperties("rag_search", map("query", "{message}"))));
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getPriority() {
            return priority;
        }

        public void setPriority(int priority) {
            this.priority = priority;
        }

        public AgentIntent getIntent() {
            return intent;
        }

        public void setIntent(AgentIntent intent) {
            this.intent = intent;
        }

        public AgentRiskLevel getRiskLevel() {
            return riskLevel;
        }

        public void setRiskLevel(AgentRiskLevel riskLevel) {
            this.riskLevel = riskLevel;
        }

        public AgentWorkflowType getWorkflowType() {
            return workflowType;
        }

        public void setWorkflowType(AgentWorkflowType workflowType) {
            this.workflowType = workflowType;
        }

        public boolean isHumanHandoff() {
            return humanHandoff;
        }

        public void setHumanHandoff(boolean humanHandoff) {
            this.humanHandoff = humanHandoff;
        }

        public List<String> getMatchAny() {
            return matchAny;
        }

        public void setMatchAny(List<String> matchAny) {
            this.matchAny = matchAny == null ? new ArrayList<>() : matchAny;
        }

        public List<ToolStepProperties> getSteps() {
            return steps;
        }

        public void setSteps(List<ToolStepProperties> steps) {
            this.steps = steps == null ? new ArrayList<>() : steps;
        }
    }

    public static class ToolStepProperties {
        private String tool;
        private Map<String, Object> arguments = new LinkedHashMap<>();

        public ToolStepProperties() {
        }

        public ToolStepProperties(String tool, Map<String, Object> arguments) {
            this.tool = tool;
            this.arguments = arguments == null ? new LinkedHashMap<>() : arguments;
        }

        public String getTool() {
            return tool;
        }

        public void setTool(String tool) {
            this.tool = tool;
        }

        public Map<String, Object> getArguments() {
            return arguments;
        }

        public void setArguments(Map<String, Object> arguments) {
            this.arguments = arguments == null ? new LinkedHashMap<>() : arguments;
        }
    }

    public static class ToolPolicyProperties {
        private boolean enabled = true;
        private AgentRiskLevel riskLevel;
        private List<AgentWorkflowType> allowedWorkflows = new ArrayList<>();

        public ToolPolicyProperties() {
        }

        public ToolPolicyProperties(boolean enabled, AgentRiskLevel riskLevel, List<AgentWorkflowType> allowedWorkflows) {
            this.enabled = enabled;
            this.riskLevel = riskLevel;
            this.allowedWorkflows = allowedWorkflows == null ? new ArrayList<>() : allowedWorkflows;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public AgentRiskLevel getRiskLevel() {
            return riskLevel;
        }

        public void setRiskLevel(AgentRiskLevel riskLevel) {
            this.riskLevel = riskLevel;
        }

        public List<AgentWorkflowType> getAllowedWorkflows() {
            return allowedWorkflows;
        }

        public void setAllowedWorkflows(List<AgentWorkflowType> allowedWorkflows) {
            this.allowedWorkflows = allowedWorkflows == null ? new ArrayList<>() : allowedWorkflows;
        }
    }

    public static class RiskClassifierProperties {
        private boolean enabled = true;
        private String highRiskWorkflow = "high-risk-human-handoff";
        private int minTokenOverlap = 2;
        private List<String> ambiguousMarkers = list("处理", "弄一下", "帮我看看", "怎么办", "能不能", "不想要", "不要了", "写错了");
        private Map<String, List<String>> highRiskExamples = defaultHighRiskExamples();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getHighRiskWorkflow() {
            return highRiskWorkflow;
        }

        public void setHighRiskWorkflow(String highRiskWorkflow) {
            this.highRiskWorkflow = highRiskWorkflow;
        }

        public int getMinTokenOverlap() {
            return minTokenOverlap;
        }

        public void setMinTokenOverlap(int minTokenOverlap) {
            this.minTokenOverlap = minTokenOverlap;
        }

        public List<String> getAmbiguousMarkers() {
            return ambiguousMarkers;
        }

        public void setAmbiguousMarkers(List<String> ambiguousMarkers) {
            this.ambiguousMarkers = ambiguousMarkers == null ? new ArrayList<>() : ambiguousMarkers;
        }

        public Map<String, List<String>> getHighRiskExamples() {
            return highRiskExamples;
        }

        public void setHighRiskExamples(Map<String, List<String>> highRiskExamples) {
            this.highRiskExamples = highRiskExamples == null || highRiskExamples.isEmpty()
                    ? defaultHighRiskExamples()
                    : highRiskExamples;
        }

        private static Map<String, List<String>> defaultHighRiskExamples() {
            Map<String, List<String>> defaults = new LinkedHashMap<>();
            defaults.put("refund", list("钱能不能退回来", "我不想要了想把钱退回来", "买错了可以退钱吗", "这单能不能原路退回"));
            defaults.put("return_goods", list("东西不想留了怎么寄回去", "商品不合适想退回", "收到后不满意要退掉"));
            defaults.put("cancel_order", list("这单不要发了", "我不想要这个订单了", "刚下的单不想买了", "帮我把这单停掉"));
            defaults.put("change_address", list("收货地方写错了", "地址填错了帮我换一个", "能不能改收货信息", "配送地址想换一下"));
            defaults.put("compensation", list("能不能赔我一点", "商品坏了需要补偿", "延误了有没有赔偿", "给我补个差价"));
            defaults.put("payment_issue", list("付款扣了但是订单没成功", "支付出了问题", "钱扣了没看到订单", "重复扣款了"));
            defaults.put("account_issue", list("账号被盗了", "账户异常登录", "会员账号不是我操作的", "有人用了我的账号"));
            return defaults;
        }
    }

    public static class ApprovalProperties {
        private boolean enabled = true;
        private String initialState = "CREATED";
        private List<String> terminalStates = list("APPROVED", "REJECTED", "CANCELLED", "CLOSED");
        private Map<String, List<String>> transitions = defaultApprovalTransitions();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getInitialState() {
            return initialState;
        }

        public void setInitialState(String initialState) {
            this.initialState = initialState;
        }

        public List<String> getTerminalStates() {
            return terminalStates;
        }

        public void setTerminalStates(List<String> terminalStates) {
            this.terminalStates = terminalStates == null ? new ArrayList<>() : terminalStates;
        }

        public Map<String, List<String>> getTransitions() {
            return transitions;
        }

        public void setTransitions(Map<String, List<String>> transitions) {
            this.transitions = transitions == null || transitions.isEmpty() ? defaultApprovalTransitions() : transitions;
        }

        private static Map<String, List<String>> defaultApprovalTransitions() {
            Map<String, List<String>> defaults = new LinkedHashMap<>();
            defaults.put("CREATED", list("PENDING_REVIEW", "CANCELLED"));
            defaults.put("PENDING_REVIEW", list("APPROVED", "REJECTED", "CANCELLED"));
            defaults.put("APPROVED", list("CLOSED"));
            defaults.put("REJECTED", list("CLOSED"));
            defaults.put("CANCELLED", List.of());
            defaults.put("CLOSED", List.of());
            return defaults;
        }
    }
}
