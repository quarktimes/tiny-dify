package com.dify.modules.workflow.service.engine.executor;

import com.dify.modules.provider.service.adapter.dto.ChatMessage;
import com.dify.modules.provider.service.adapter.dto.ToolCall;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 工作流执行上下文。
 * <p>
 * 变量按 nodeKey 作用域存储：ctx.set(nodeKey, varName, value) → 内部键为 "nodeKey.varName"。
 * resolve(expr) 替换 {{var}} 或 {{nodeKey.varName}} 模板。
 */
public class ExecutionContext {

    private final String userMessage;
    private final Map<String, Object> variables = new HashMap<>();
    private List<Map<String, Object>> tools;
    private Function<ToolCall, String> toolExecutor;
    private List<ChatMessage> chatHistory;

    private static final Pattern EXPR_PATTERN = Pattern.compile("\\{\\{\\s*([\\w.]+)\\s*}}");

    public ExecutionContext(String userMessage) {
        this.userMessage = userMessage;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public void setTools(List<Map<String, Object>> tools) {
        this.tools = tools;
    }

    public List<Map<String, Object>> getTools() {
        return tools;
    }

    public void setToolExecutor(Function<ToolCall, String> toolExecutor) {
        this.toolExecutor = toolExecutor;
    }

    public Function<ToolCall, String> getToolExecutor() {
        return toolExecutor;
    }

    public void setChatHistory(List<ChatMessage> chatHistory) {
        this.chatHistory = chatHistory;
    }

    public List<ChatMessage> getChatHistory() {
        return chatHistory;
    }

    /**
     * 以 nodeKey 作用域写入变量。
     * 内部存储为 "nodeKey.varName" → value，同时保留简名 varName → value 以便按名查找。
     */
    public void set(String nodeKey, String varName, Object value) {
        variables.put(nodeKey + "." + varName, value);
        variables.put(varName, value);
    }

    /**
     * 直接写入变量（无作用域前缀）。
     */
    public void set(String varName, Object value) {
        variables.put(varName, value);
    }

    /**
     * 读取变量。
     */
    @SuppressWarnings("unchecked")
    public <T> T get(String name) {
        return (T) variables.get(name);
    }

    /**
     * 解析 {{varName}} 或 {{nodeKey.varName}} 表达式为实际变量值。
     * 优先精确匹配，无匹配时返回空字符串。
     */
    public String resolve(String expr) {
        if (expr == null) return null;
        StringBuffer sb = new StringBuffer(expr.length() + 16);
        Matcher m = EXPR_PATTERN.matcher(expr);
        while (m.find()) {
            Object val = variables.get(m.group(1));
            m.appendReplacement(sb, val != null ? Matcher.quoteReplacement(val.toString()) : "");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * 当前已存储的所有变量。
     */
    public Map<String, Object> getAllVariables() {
        return new HashMap<>(variables);
    }

    /**
     * 返回上下文快照（变量副本），用于持久化执行记录。
     */
    public Map<String, Object> snapshot() {
        return new HashMap<>(variables);
    }
}
