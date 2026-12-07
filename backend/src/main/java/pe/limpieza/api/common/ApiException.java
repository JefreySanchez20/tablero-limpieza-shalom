package pe.limpieza.api.common;

import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Excepción de negocio que se traduce al formato {@link ApiError}. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, String> fields;
    private final OffsetDateTime lockedUntil;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null, null);
    }

    public ApiException(HttpStatus status, String code, String message, Map<String, String> fields,
                        OffsetDateTime lockedUntil) {
        super(message);
        this.status = status;
        this.code = code;
        this.fields = fields;
        this.lockedUntil = lockedUntil;
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    public static ApiException validation(String field, String fieldMessage) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Revisa los datos ingresados.",
                Map.of(field, fieldMessage), null);
    }

    public static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Usuario o contraseña incorrectos.");
    }

    public static ApiException accountDisabled() {
        return new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED",
                "Tu usuario está desactivado, habla con tu jefe.");
    }

    public static ApiException accountLocked(OffsetDateTime until) {
        return new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                "Demasiados intentos fallidos. Tu cuenta está bloqueada por unos minutos.", null, until);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, String> getFields() {
        return fields;
    }

    public OffsetDateTime getLockedUntil() {
        return lockedUntil;
    }

    public ApiError toApiError() {
        return new ApiError(code, getMessage(), fields, lockedUntil);
    }
}
