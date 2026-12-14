package cl.esfocar.backend_esfocar.service;

import cl.esfocar.backend_esfocar.dto.*;
import cl.esfocar.backend_esfocar.exception.RecursoDuplicadoException;
import cl.esfocar.backend_esfocar.model.Usuario;
import cl.esfocar.backend_esfocar.repository.UsuarioRepository;
import cl.esfocar.backend_esfocar.util.RutUtils;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Lógica de negocio para autenticación y administración de usuarios.
 */
@Service
public class UsuarioService {

    private static final Pattern RUT_PATTERN =
            Pattern.compile("^[0-9]{7,8}-[0-9K]$");

    private final UsuarioRepository usuarioRepository;

    public UsuarioService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    // ── Registro ─────────────────────────────────────────────────────────────

    @Transactional
    public UsuarioResponse registrar(RegistroRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("La solicitud de registro es obligatoria.");
        }

        String rol = normalizarRolRegistro(req.rol());
        String correoNormalizado = req.correo() != null ? req.correo().trim().toLowerCase() : null;
        if (correoNormalizado == null || correoNormalizado.isBlank()) {
            throw new IllegalArgumentException("El correo es obligatorio.");
        }

        String rutNormalizado = (req.rut() != null && !req.rut().isBlank())
                ? RutUtils.normalizarRut(req.rut())
                : null;

        // Si es Estudiante el RUT es obligatorio; si cualquier rol lo proporciona, debe ser válido
        if ("Estudiante".equals(rol) && rutNormalizado == null) {
            throw new IllegalArgumentException("El RUT es obligatorio para el rol Estudiante.");
        }
        if (rutNormalizado != null && !RUT_PATTERN.matcher(rutNormalizado).matches()) {
            throw new IllegalArgumentException(
                    "El RUT no tiene un formato válido. Use el formato 12345678-9.");
        }

        // Verificar correo único (409 CONFLICT)
        if (usuarioRepository.existsByCorreoIgnoreCase(correoNormalizado)) {
            throw new RecursoDuplicadoException("El correo ya está registrado: " + correoNormalizado);
        }

        // Verificar RUT único normalizado (409 CONFLICT)
        if (rutNormalizado != null && usuarioRepository.existsByRutIgnoreCase(rutNormalizado)) {
            throw new RecursoDuplicadoException("El RUT ya está registrado: " + rutNormalizado);
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(req.nombre() != null ? req.nombre().trim() : null);
        usuario.setApellido(req.apellido() != null ? req.apellido().trim() : null);
        usuario.setRut(rutNormalizado);
        usuario.setFechaNacimiento(req.fechaNacimiento() != null ? req.fechaNacimiento().trim() : null);
        usuario.setCorreo(correoNormalizado);
        usuario.setContrasena(req.contrasena());   // En producción: BCrypt
        usuario.setRol(rol);
        usuario.setCuentaActiva(false);             // Pendiente de aprobación

        Usuario guardado = usuarioRepository.save(usuario);
        return toResponse(guardado);
    }

    // ── Login ─────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public UsuarioResponse login(LoginRequest req) {
        String correoNormalizado = req.correo() != null ? req.correo().trim().toLowerCase() : "";
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correoNormalizado)
                .orElseThrow(() -> new IllegalArgumentException("Correo o contraseña incorrectos."));

        if (!usuario.getContrasena().equals(req.contrasena())) {
            throw new IllegalArgumentException("Correo o contraseña incorrectos.");
        }

        // Bloquear cuentas inactivas que no sean Admin
        if (!Boolean.TRUE.equals(usuario.getCuentaActiva())
                && !"Admin".equalsIgnoreCase(usuario.getRol())) {
            throw new IllegalStateException(
                    "Cuenta pendiente de aprobación por el Administrador.");
        }

        return toResponse(usuario);
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarTodos() {
        return usuarioRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorId(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado con id: " + id));
        return toResponse(usuario);
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarPendientes() {
        return usuarioRepository.findByCuentaActivaFalse()
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarPorRol(String rol) {
        String rolNormalizado = normalizarRolFiltro(rol);
        return usuarioRepository.findByRol(rolNormalizado)
                .stream().map(this::toResponse).toList();
    }

    // ── Administración ────────────────────────────────────────────────────────

    @Transactional
    public UsuarioResponse aprobarCuenta(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado con id: " + id));
        usuario.setCuentaActiva(true);
        return toResponse(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResponse actualizarRol(Long id, ActualizarRolRequest req) {
        String nuevoRol = normalizarRolAdministrable(req != null ? req.rol() : null);
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado con id: " + id));
        usuario.setRol(nuevoRol);
        return toResponse(usuarioRepository.save(usuario));
    }

    @Transactional
    public void eliminar(Long id) {
        if (!usuarioRepository.existsById(id)) {
            throw new EntityNotFoundException("Usuario no encontrado con id: " + id);
        }
        usuarioRepository.deleteById(id);
    }

    // ── Auxiliares y Mapeo ────────────────────────────────────────────────────

    private String normalizarRolRegistro(String rol) {
        if (rol == null || rol.isBlank()) {
            throw new IllegalArgumentException("Solo se pueden registrar roles 'Docente' o 'Estudiante'.");
        }
        String limpio = rol.trim();
        if ("Docente".equalsIgnoreCase(limpio)) {
            return "Docente";
        }
        if ("Estudiante".equalsIgnoreCase(limpio)) {
            return "Estudiante";
        }
        throw new IllegalArgumentException("Solo se pueden registrar roles 'Docente' o 'Estudiante'.");
    }

    private String normalizarRolAdministrable(String rol) {
        if (rol == null || rol.isBlank()) {
            throw new IllegalArgumentException("Rol inválido. Use: Admin, Docente o Estudiante.");
        }
        String limpio = rol.trim();
        if ("Admin".equalsIgnoreCase(limpio)) {
            return "Admin";
        }
        if ("Docente".equalsIgnoreCase(limpio)) {
            return "Docente";
        }
        if ("Estudiante".equalsIgnoreCase(limpio)) {
            return "Estudiante";
        }
        throw new IllegalArgumentException("Rol inválido. Use: Admin, Docente o Estudiante.");
    }

    private String normalizarRolFiltro(String rol) {
        if (rol == null || rol.isBlank()) {
            return "";
        }
        String limpio = rol.trim();
        if ("Admin".equalsIgnoreCase(limpio)) return "Admin";
        if ("Docente".equalsIgnoreCase(limpio)) return "Docente";
        if ("Estudiante".equalsIgnoreCase(limpio)) return "Estudiante";
        return limpio;
    }

    private UsuarioResponse toResponse(Usuario u) {
        return new UsuarioResponse(
                u.getId(),
                u.getNombre(),
                u.getApellido(),
                u.getRut(),
                u.getFechaNacimiento(),
                u.getCorreo(),
                u.getRol(),
                u.getCuentaActiva()
        );
    }
}
