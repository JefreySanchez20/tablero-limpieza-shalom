package pe.limpieza.api.push;

/** El admin asignó (o movió) una tarjeta de hoy a un trabajador. Se notifica después del commit. */
public record AssignedTodayEvent(Long workerId, String zoneName) {
}
