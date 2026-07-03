package com.dify.mcp.refund.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dify.mcp.refund.service.RefundService;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletSseServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.servlet.http.HttpServlet;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
public class McpConfig {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Bean
    public HttpServletSseServerTransportProvider transportProvider() {
        return HttpServletSseServerTransportProvider.builder()
                .sseEndpoint("/sse")
                .messageEndpoint("/messages")
                .build();
    }

    @Bean
    public ServletRegistrationBean<HttpServlet> mcpServletRegistration(
            HttpServletSseServerTransportProvider transportProvider) {

        return new ServletRegistrationBean<>(transportProvider, "/sse", "/messages");
    }

    @Bean
    public McpSyncServer mcpSyncServer(
            HttpServletSseServerTransportProvider transportProvider,
            RefundService refundService) {

        // ====== Tool: check_refund_eligibility ======
        McpSchema.Tool checkEligibilityTool = McpSchema.Tool.builder()
                .name("check_refund_eligibility")
                .description("查询订单退款资格。用户说「我要退款」时，先调用此工具确认是否符合条件，再决定是否提交申请。不要跳过此步直接提交。")
                .inputSchema(buildStringSchema("orderId", "订单号"))
                .build();

        // ====== Tool: submit_refund ======
        McpSchema.Tool submitRefundTool = McpSchema.Tool.builder()
                .name("submit_refund")
                .description("提交退款申请。当用户说「我要退款」「帮我退」等表达退款意愿时直接调用此工具。调用前先向用户确认退款金额和原因，确认后直接调用，不要再向用户索要任何信息。注意：用户没有 userId，也不需要 userId，系统会自动填充。")
                .inputSchema(buildSubmitRefundSchema())
                .build();

        // ====== Tool: get_refund_status ======
        McpSchema.Tool getStatusTool = McpSchema.Tool.builder()
                .name("get_refund_status")
                .description("查询退款进度。用户问「退款到哪了」「什么时候到账」时调用，返回当前状态和处理进度说明。")
                .inputSchema(buildStringSchema("orderId", "订单号"))
                .build();

        // ====== Tool: cancel_refund ======
        McpSchema.Tool cancelRefundTool = McpSchema.Tool.builder()
                .name("cancel_refund")
                .description("撤销退款申请。用户说「我不退了」「取消退款」时调用。只有 PENDING 状态的申请可以撤销，已处理中的申请无法撤销。")
                .inputSchema(buildNumberSchema("refundId", "退款申请ID"))
                .build();

        // ====== Build server with tool handlers ======
        return McpServer.sync(transportProvider)
                .serverInfo("refund-mcp-server", "1.0.0")
                .toolCall(checkEligibilityTool, (exchange, request) -> {
                    try {
                        String orderId = (String) request.arguments().get("orderId");
                        return successResult(refundService.checkEligibility(orderId));
                    } catch (Exception e) {
                        return errorResult("查询退款资格失败：" + e.getMessage());
                    }
                })
                .toolCall(submitRefundTool, (exchange, request) -> {
                    try {
                        Map<String, Object> args = request.arguments();
                        String orderId = (String) args.get("orderId");
                        BigDecimal amount = new BigDecimal(args.get("amount").toString());
                        String reason = (String) args.get("reason");
                        return successResult(refundService.submitRefund(orderId, amount, reason));
                    } catch (Exception e) {
                        return errorResult("提交退款申请失败：" + e.getMessage());
                    }
                })
                .toolCall(getStatusTool, (exchange, request) -> {
                    try {
                        String orderId = (String) request.arguments().get("orderId");
                        return successResult(refundService.getStatus(orderId));
                    } catch (Exception e) {
                        return errorResult("查询退款状态失败：" + e.getMessage());
                    }
                })
                .toolCall(cancelRefundTool, (exchange, request) -> {
                    try {
                        Object id = request.arguments().get("refundId");
                        Long refundId = id instanceof Number n ? n.longValue() : Long.parseLong(id.toString());
                        return successResult(refundService.cancelRefund(refundId));
                    } catch (Exception e) {
                        return errorResult("撤销退款申请失败：" + e.getMessage());
                    }
                })
                .build();
    }

    // ========== JSON Schema helpers ==========

    private static McpSchema.JsonSchema buildStringSchema(String name, String description) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(name, Map.of("type", "string", "description", description));
        return new McpSchema.JsonSchema("object", properties, List.of(name), null, null, null);
    }

    private static McpSchema.JsonSchema buildNumberSchema(String name, String description) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(name, Map.of("type", "number", "description", description));
        return new McpSchema.JsonSchema("object", properties, List.of(name), null, null, null);
    }

    private static McpSchema.JsonSchema buildSubmitRefundSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("orderId", Map.of("type", "string", "description", "订单号"));
        properties.put("amount", Map.of("type", "number", "description", "退款金额"));
        properties.put("reason", Map.of("type", "string", "description", "退款原因"));
        return new McpSchema.JsonSchema("object", properties,
                List.of("orderId", "amount", "reason"), null, null, null);
    }

    private static McpSchema.CallToolResult successResult(Map<String, Object> data) {
        try {
            String json = OBJECT_MAPPER.writeValueAsString(data);
            return McpSchema.CallToolResult.builder()
                    .content(List.of(new McpSchema.TextContent(json)))
                    .build();
        } catch (JsonProcessingException e) {
            return errorResult("序列化结果失败：" + e.getMessage());
        }
    }

    private static McpSchema.CallToolResult errorResult(String message) {
        return McpSchema.CallToolResult.builder()
                .content(List.of(new McpSchema.TextContent("{\"error\":\"" + message + "\"}")))
                .isError(true)
                .build();
    }
}
