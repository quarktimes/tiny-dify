package com.dify.modules.provider.handler;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dify.common.util.AESEncryptor;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.springframework.util.StringUtils;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class EncryptedMapTypeHandler extends BaseTypeHandler<Map<String, String>> {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final AESEncryptor ENCRYPTOR;

    static {
        String key = System.getProperty("dify.encryption.key");
        if (!StringUtils.hasText(key)) {
            key = System.getenv("DIFY_ENCRYPTION_KEY");
        }
        if (!StringUtils.hasText(key)) {
            throw new IllegalStateException(
                    "Encryption key not configured. Set -Ddify.encryption.key=... or DIFY_ENCRYPTION_KEY env var");
        }
        ENCRYPTOR = new AESEncryptor(key);
    }

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, Map<String, String> parameter, JdbcType jdbcType)
            throws SQLException {
        try {
            String json = MAPPER.writeValueAsString(parameter);
            ps.setString(i, ENCRYPTOR.encrypt(json));
        } catch (Exception e) {
            throw new SQLException("Failed to encrypt auth config", e);
        }
    }

    @Override
    public Map<String, String> getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return decrypt(rs.getString(columnName));
    }

    @Override
    public Map<String, String> getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return decrypt(rs.getString(columnIndex));
    }

    @Override
    public Map<String, String> getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return decrypt(cs.getString(columnIndex));
    }

    private Map<String, String> decrypt(String encrypted) throws SQLException {
        if (encrypted == null) {
            return null;
        }
        try {
            String json = ENCRYPTOR.decrypt(encrypted);
            Map<String, String> map = MAPPER.readValue(json, new TypeReference<Map<String, String>>() {});
            return map != null ? map : new HashMap<>();
        } catch (Exception e) {
            throw new SQLException("Failed to decrypt auth config", e);
        }
    }
}
