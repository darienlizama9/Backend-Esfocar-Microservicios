package cl.esfocar.backend_esfocar.controller;

import cl.esfocar.backend_esfocar.dto.ActualizarRolRequest;
import cl.esfocar.backend_esfocar.dto.LoginRequest;
import cl.esfocar.backend_esfocar.dto.RegistroRequest;
import cl.esfocar.backend_esfocar.dto.UsuarioResponse;
import cl.esfocar.backend_esfocar.exception.GlobalExceptionHandler;
import cl.esfocar.backend_esfocar.exception.RecursoDuplicadoException;
import cl.esfocar.backend_esfocar.service.UsuarioService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private UsuarioController usuarioController;

    private MockMvc mockMvc;
    private UsuarioResponse usuarioResponse;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(usuarioController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        usuarioResponse = new UsuarioResponse(
                1L, "Juan", "Pérez", "12345678-K",
                "15/03/2000", "juan@esfocar.cl", "Estudiante", false
        );
    }

    @Test
    @DisplayName("POST /api/usuarios/registro -> 201 CREATED con usuario persistido")
    void testRegistrar201() throws Exception {
        when(usuarioService.registrar(any(RegistroRequest.class))).thenReturn(usuarioResponse);

        String body = """
                {
                  "nombre": "Juan",
                  "apellido": "Pérez",
                  "rut": "12.345.678-k",
                  "fechaNacimiento": "15/03/2000",
                  "correo": "juan@esfocar.cl",
                  "contrasena": "password123",
                  "rol": "Estudiante"
                }
                """;

        mockMvc.perform(post("/api/usuarios/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.rut").value("12345678-K"))
                .andExpect(jsonPath("$.correo").value("juan@esfocar.cl"));
    }

    @Test
    @DisplayName("POST /api/usuarios/registro -> 400 BAD REQUEST ante campos inválidos")
    void testRegistrar400Validacion() throws Exception {
        String bodyInvalido = """
                {
                  "nombre": "",
                  "apellido": "Pérez",
                  "rut": "12345678-K",
                  "fechaNacimiento": "15/03/2000",
                  "correo": "correo-malo",
                  "contrasena": "123",
                  "rol": "Estudiante"
                }
                """;

        mockMvc.perform(post("/api/usuarios/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.campos.nombre").exists())
                .andExpect(jsonPath("$.campos.correo").exists())
                .andExpect(jsonPath("$.campos.contrasena").exists());
    }

    @Test
    @DisplayName("POST /api/usuarios/registro -> 409 CONFLICT ante RUT o correo duplicado")
    void testRegistrar409Duplicado() throws Exception {
        when(usuarioService.registrar(any(RegistroRequest.class)))
                .thenThrow(new RecursoDuplicadoException("El RUT ya está registrado: 12345678-K"));

        String body = """
                {
                  "nombre": "Juan",
                  "apellido": "Pérez",
                  "rut": "12345678-K",
                  "fechaNacimiento": "15/03/2000",
                  "correo": "juan@esfocar.cl",
                  "contrasena": "password123",
                  "rol": "Estudiante"
                }
                """;

        mockMvc.perform(post("/api/usuarios/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("El RUT ya está registrado: 12345678-K"));

        when(usuarioService.registrar(any(RegistroRequest.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint uk_usuarios_rut"));

        mockMvc.perform(post("/api/usuarios/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("POST /api/usuarios/login -> 200 OK y 403 FORBIDDEN si cuenta está pendiente")
    void testLogin() throws Exception {
        when(usuarioService.login(any(LoginRequest.class))).thenReturn(usuarioResponse);

        String body = """
                {
                  "correo": "juan@esfocar.cl",
                  "contrasena": "password123"
                }
                """;

        mockMvc.perform(post("/api/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("juan@esfocar.cl"));

        when(usuarioService.login(any(LoginRequest.class)))
                .thenThrow(new IllegalStateException("Cuenta pendiente de aprobación por el Administrador."));

        mockMvc.perform(post("/api/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("GET, PUT y DELETE de /api/usuarios")
    void testConsultasYAdministracionEndpoints() throws Exception {
        when(usuarioService.listarTodos()).thenReturn(List.of(usuarioResponse));
        when(usuarioService.obtenerPorId(1L)).thenReturn(usuarioResponse);
        when(usuarioService.listarPendientes()).thenReturn(List.of(usuarioResponse));
        when(usuarioService.listarPorRol("Docente")).thenReturn(List.of());

        mockMvc.perform(get("/api/usuarios")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(1));
        mockMvc.perform(get("/api/usuarios/")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(1));
        mockMvc.perform(get("/api/usuarios/1")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        mockMvc.perform(get("/api/usuarios/pendientes")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(1));
        mockMvc.perform(get("/api/usuarios/rol/Docente")).andExpect(status().isOk());

        UsuarioResponse aprobado = new UsuarioResponse(
                1L, "Juan", "Pérez", "12345678-K",
                "15/03/2000", "juan@esfocar.cl", "Docente", true
        );
        when(usuarioService.aprobarCuenta(1L)).thenReturn(aprobado);
        when(usuarioService.actualizarRol(eq(1L), any(ActualizarRolRequest.class))).thenReturn(aprobado);

        mockMvc.perform(put("/api/usuarios/1/aprobar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentaActiva").value(true));

        mockMvc.perform(put("/api/usuarios/1/rol")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"Docente\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("Docente"));

        doNothing().when(usuarioService).eliminar(1L);
        mockMvc.perform(delete("/api/usuarios/1")).andExpect(status().isNoContent());

        when(usuarioService.obtenerPorId(99L)).thenThrow(new EntityNotFoundException("No encontrado"));
        mockMvc.perform(get("/api/usuarios/99")).andExpect(status().isNotFound());
    }
}
