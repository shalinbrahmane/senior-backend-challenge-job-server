package com.jobserver.infrastructure.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Shared utility for JSON serialization/deserialization across repositories.
 * Eliminates duplication between PostgresJobRepository and PostgresTaskRepository.
 */
public class JsonMapper {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonMapper() {
        // Utility class - prevent instantiation
    }

    /**
     * Serialize object to JSON string for PostgreSQL JSONB storage
     */
    public static String toJson(Object obj) {
        if (obj == null) return null;
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize to JSON", e);
        }
    }

    /**
     * Deserialize JSON string from PostgreSQL JSONB storage
     */
    public static Object fromJson(String json) {
        if (json == null) return null;
        try {
            return MAPPER.readValue(json, Object.class);
        } catch (Exception e) {
            return json; // Return raw string if deserialization fails
        }
    }
}
