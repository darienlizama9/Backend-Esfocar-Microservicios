package cl.esfocar.backend_esfocar.exception;

/**
 * Excepción lanzada cuando se intenta registrar o crear un recurso que ya existe
 * (por ejemplo, RUT o correo electrónico duplicado). Se mapea a HTTP 409 CONFLICT.
 */
public class RecursoDuplicadoException extends RuntimeException {

    public RecursoDuplicadoException(String message) {
        super(message);
    }
}
