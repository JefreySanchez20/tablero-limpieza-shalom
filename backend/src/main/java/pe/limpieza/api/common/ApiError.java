package pe.limpieza.api.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String error, String message, Map<String, String> fields, OffsetDateTime lockedUntil) {

    public static ApiError of(String error, String message) {
        return new ApiError(error, message, null, null);
    }
}
