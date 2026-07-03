package com.dify.modules.chat.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * A 股实时行情查询工具。
 * 通过新浪财经免费接口获取实时数据。
 */
@Component
public class StockTool implements ToolExecutor {

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String getName() {
        return "stock_query";
    }

    @Override
    public String getDescription() {
        return "查询A股实时行情，包括当前股价、涨跌幅、今日最高/最低价、成交量、成交额等。输入股票代码或名称。";
    }

    @Override
    public Map<String, Object> getParametersSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();

        Map<String, Object> codeProp = new LinkedHashMap<>();
        codeProp.put("type", "string");
        codeProp.put("description", "股票代码，如 600519（贵州茅台）、000001（平安银行）、300750（宁德时代）");
        properties.put("stock_code", codeProp);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", new String[]{"stock_code"});
        return schema;
    }

    @Override
    public String execute(String arguments) {
        try {
            Map<String, String> args = objectMapper.readValue(arguments,
                    new TypeReference<Map<String, String>>() {});
            String stockCode = args.get("stock_code");
            if (stockCode == null || stockCode.isBlank()) {
                return "请提供股票代码";
            }
            return fetchStockQuote(stockCode.trim());
        } catch (Exception e) {
            return "查询失败：" + e.getMessage();
        }
    }

    private String fetchStockQuote(String code) {
        String prefix = detectPrefix(code);
        String fullCode = prefix + code;

        Request request = new Request.Builder()
                .url("https://hq.sinajs.cn/list=" + fullCode)
                .header("Referer", "https://finance.sina.com.cn")
                .get()
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return "查询失败：HTTP " + response.code();
            }
            String body = response.body().string();
            return parseSinaResponse(body, code);
        } catch (Exception e) {
            return "查询失败：" + e.getMessage();
        }
    }

    private String detectPrefix(String code) {
        if (code.startsWith("6")) return "sh";
        if (code.startsWith("0") || code.startsWith("3")) return "sz";
        if (code.startsWith("4") || code.startsWith("8")) return "bj";
        return "sh"; // default
    }

    private String parseSinaResponse(String raw, String code) {
        // 格式: var hq_str_sh600519="...";
        int start = raw.indexOf('"');
        int end = raw.lastIndexOf('"');
        if (start < 0 || end <= start) {
            return "未能解析到股票数据，请检查股票代码是否正确";
        }

        String data = raw.substring(start + 1, end);
        if (data.isEmpty() || data.contains("FAILED")) {
            return "未找到股票代码 " + code + " 的数据，请确认代码是否正确";
        }

        String[] fields = data.split(",");
        if (fields.length < 32) {
            return "数据格式异常";
        }

        String name = fields[0];
        String open = fields[1];
        String yesterdayClose = fields[2];
        String currentPrice = fields[3];
        String high = fields[4];
        String low = fields[5];
        String volume = fields[8];   // 成交量（手）
        String amount = fields[9];   // 成交额（万元）
        String date = fields[30];
        String time = fields[31];

        // 计算涨跌幅
        double current = parseDouble(currentPrice);
        double close = parseDouble(yesterdayClose);
        double change = current - close;
        double changePercent = close != 0 ? (change / close) * 100 : 0;

        return String.format(
                "【%s（%s）】实时行情 %s %s\n" +
                "当前价：%.2f\n" +
                "涨跌额：%.2f\n" +
                "涨跌幅：%.2f%%\n" +
                "今开：%s\n" +
                "昨收：%s\n" +
                "最高：%s\n" +
                "最低：%s\n" +
                "成交量：%s 手\n" +
                "成交额：%s 万元",
                name, code, date, time,
                current, change, changePercent,
                open, yesterdayClose, high, low,
                volume, amount
        );
    }

    private double parseDouble(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
