package com.dify.modules.knowledge.service;

import com.dify.modules.knowledge.config.KnowledgeProperties;
import com.dify.modules.knowledge.entity.KnowledgeDocumentPo;
import com.dify.modules.knowledge.service.EmbeddingClient;
import com.dify.modules.knowledge.repository.VectorRepository;
import com.dify.modules.knowledge.mapper.KnowledgeDocumentMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档异步处理管线。
 * <p>
 * 五个环节，每个拆成独立方法：
 * 1. 状态更新 → PROCESSING
 * 2. extractText(filePath, fileType) → String
 * 3. splitChunks(text) → List<ChunkDTO>
 * 4. embedChunks(List<ChunkDTO>) → List<ChunkDTO>（补上 embedding）
 * 5. saveChunks(documentId, knowledgeBaseId, List<ChunkDTO>)
 */
@Slf4j
@Component
public class DocumentProcessor {

    /** 每批最多 100 条 */
    private static final int EMBED_BATCH_SIZE = 100;
    /** 目标块大小（token 数） */
    private static final int CHUNK_SIZE = 512;
    /** 相邻块重叠（token 数） */
    private static final int CHUNK_OVERLAP = 64;

    private final KnowledgeDocumentMapper documentMapper;
    private final EmbeddingClient embeddingClient;
    private final VectorRepository vectorRepository;
    private final KnowledgeProperties properties;

    public DocumentProcessor(KnowledgeDocumentMapper documentMapper,
                             EmbeddingClient embeddingClient,
                             VectorRepository vectorRepository,
                             KnowledgeProperties properties) {
        this.documentMapper = documentMapper;
        this.embeddingClient = embeddingClient;
        this.vectorRepository = vectorRepository;
        this.properties = properties;
    }

    // ============================================================
    //  管线入口
    // ============================================================

    @Async("documentExecutor")
    public void process(Long documentId) {
        KnowledgeDocumentPo doc = documentMapper.selectById(documentId);
        if (doc == null) {
            log.warn("[doc] process skipped, doc not found: {}", documentId);
            return;
        }

        try {
            // 1) 状态更新
            doc.setStatus("PROCESSING");
            documentMapper.updateById(doc);
            log.info("[doc] start processing: id={}, file={}", documentId, doc.getFileName());

            // 2) 解析
            String text = extractText(doc.getFilePath(), doc.getFileType());

            // 3) 分块
            List<ChunkDTO> chunks = splitChunks(text);
            log.info("[doc] split into {} chunks", chunks.size());

            // 4) 向量化
            chunks = embedChunks(chunks);
            log.info("[doc] embedding done for {} chunks", chunks.size());

            // 5) 存储
            saveChunks(doc.getId(), doc.getKnowledgeBaseId(), chunks);

            // 全部成功
            doc.setStatus("DONE");
            doc.setChunkCount(chunks.size());
            documentMapper.updateById(doc);
            log.info("[doc] processing done: id={}, chunks={}", documentId, chunks.size());

        } catch (Exception e) {
            log.error("[doc] processing failed: id={}", documentId, e);
            doc.setStatus("FAILED");
            String msg = e.getMessage();
            doc.setErrorMessage(msg != null ? msg.substring(0, Math.min(500, msg.length())) : "未知错误");
            documentMapper.updateById(doc);
        }
    }

    // ============================================================
    //  环节 2 — 解析
    // ============================================================

    private String extractText(String filePath, String fileType) throws IOException {
        Path path = Path.of(filePath);

        if ("txt".equals(fileType) || "md".equals(fileType)) {
            return Files.readString(path, StandardCharsets.UTF_8);
        }

        if ("pdf".equals(fileType)) {
            return extractPdfText(path);
        }

        throw new IOException("不支持的文件类型: " + fileType);
    }

    private String extractPdfText(Path path) throws IOException {
        try (PDDocument doc = PDDocument.load(path.toFile())) {
            if (doc.isEncrypted()) {
                throw new IOException("加密 PDF 无法解析");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(doc);
            if (text == null || text.isBlank()) {
                throw new IOException("扫描版 PDF 暂不支持，请使用包含文字层的 PDF");
            }
            return text;
        } catch (IOException e) {
            if (e.getMessage() != null && (e.getMessage().contains("加密") || e.getMessage().contains("扫描"))) {
                throw e;
            }
            throw new IOException("PDF 解析失败: " + e.getMessage(), e);
        }
    }

    // ============================================================
    //  环节 3 — 分块
    // ============================================================

    private List<ChunkDTO> splitChunks(String text) {
        List<ChunkDTO> chunks = new ArrayList<>();
        int start = 0;
        int idx = 0;

        while (start < text.length()) {
            int end = findChunkEnd(text, start);
            if (end <= start) break;

            String content = text.substring(start, end).trim();
            if (!content.isEmpty()) {
                chunks.add(new ChunkDTO(idx++, content, estimateTokens(content)));
            }

            // 已触底，最后一 chunk 不需要 overlap
            if (end >= text.length()) break;

            // 计算 overlap 起始位置（从 end 往回退 ~CHUNK_OVERLAP token）
            int overlapStart = retreatTokens(text, end, CHUNK_OVERLAP);
            start = Math.max(overlapStart, start + 1);
        }

        return chunks;
    }

    /** 从 start 往后走，找到适合截断的位置（目标 ~CHUNK_SIZE token）。 */
    private int findChunkEnd(String text, int start) {
        int pos = start;
        int tokens = 0;
        // 只记录达到 70% 目标后的断点，避免在开头不远处就截断
        int minTokens = CHUNK_SIZE * 70 / 100;
        int lastParaBreak = -1;   // \n\n 位置
        int lastSentBreak = -1;   // 。？！位置

        while (pos < text.length() && tokens < CHUNK_SIZE) {
            char c = text.charAt(pos);
            tokens += tokenCount(c);

            if (tokens >= minTokens) {
                // 段落边界（仅当达到阈值后记录）
                if (c == '\n' && pos + 1 < text.length() && text.charAt(pos + 1) == '\n') {
                    lastParaBreak = pos + 2;
                }
                // 句子边界
                if (c == '。' || c == '！' || c == '？') {
                    lastSentBreak = pos + 1;
                }
            }

            pos++;
        }

        if (pos >= text.length()) return text.length();

        // 优先级：段落 > 句子 > 字符数截断
        if (lastParaBreak > start) return lastParaBreak;
        if (lastSentBreak > start) return lastSentBreak;
        return pos;
    }

    /** 从 end 往左退 tokenCount 个 token，返回对应的字符位置。 */
    private int retreatTokens(String text, int end, int tokenCount) {
        int pos = end;
        int tokens = 0;
        while (pos > 0 && tokens < tokenCount) {
            pos--;
            tokens += tokenCount(text.charAt(pos));
        }
        return pos;
    }

    private int tokenCount(char c) {
        return (c > 0x4E00 && c < 0x9FFF) ? 2 : 1;
    }

    private int estimateTokens(String text) {
        int tokens = 0;
        for (char c : text.toCharArray()) {
            tokens += tokenCount(c);
        }
        return tokens;
    }

    // ============================================================
    //  环节 4 — 向量化
    // ============================================================

    private List<ChunkDTO> embedChunks(List<ChunkDTO> chunks) {
        if (chunks.isEmpty()) return chunks;

        String baseUrl = properties.getEmbedding().getBaseUrl();
        String apiKey = properties.getEmbedding().getApiKey();
        String model = properties.getEmbedding().getModel();

        float[][] allEmbeddings = new float[chunks.size()][];

        // 分批，每批最多 EMBED_BATCH_SIZE 条
        for (int batchStart = 0; batchStart < chunks.size(); batchStart += EMBED_BATCH_SIZE) {
            int batchEnd = Math.min(batchStart + EMBED_BATCH_SIZE, chunks.size());
            String[] batchTexts = new String[batchEnd - batchStart];
            for (int i = batchStart; i < batchEnd; i++) {
                batchTexts[i - batchStart] = chunks.get(i).getContent();
            }

            float[][] batchResult = embeddingClient.embedBatch(baseUrl, apiKey, model, batchTexts);
            System.arraycopy(batchResult, 0, allEmbeddings, batchStart, batchResult.length);
        }

        for (int i = 0; i < chunks.size(); i++) {
            chunks.get(i).setEmbedding(allEmbeddings[i]);
        }
        return chunks;
    }

    // ============================================================
    //  环节 5 — 存储
    // ============================================================

    private void saveChunks(Long documentId, Long knowledgeBaseId, List<ChunkDTO> chunks) {
        List<VectorRepository.InsertRecord> records = new ArrayList<>(chunks.size());
        for (ChunkDTO c : chunks) {
            records.add(new VectorRepository.InsertRecord(
                    documentId, knowledgeBaseId, c.getChunkIndex(), c.getContent(), c.getTokenCount(), c.getEmbedding()));
        }
        vectorRepository.batchInsert(records);
    }

    // ============================================================
    //  内部 DTO
    // ============================================================

    @Data
    public static class ChunkDTO {
        private final int chunkIndex;
        private final String content;
        private final int tokenCount;
        private float[] embedding;
    }
}
