package cl.esfocar.backend_esfocar.service;

import cl.esfocar.backend_esfocar.dto.ActualizarRolRequest;
import cl.esfocar.backend_esfocar.dto.LoginRequest;
import cl.esfocar.backend_esfocar.dto.RegistroRequest;
import cl.esfocar.backend_esfocar.dto.UsuarioResponse;
import cl.esfocar.backend_esfocar.exception.RecursoDuplicadoException;
import cl.esfocar.backend_esfocar.model.Usuario;
import cl.esfocar.backend_esfocar.repository.UsuarioRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private UsuarioService usuarioService;

    private Usuario docenteActivo;
    private Usuario estudiantePendiente;

    @BeforeEach
    void setUp() {
        docenteActivo = new Usuario(
                1L, "Carlos", "Muñoz", "11222333-4",
                "10/05/1985", "docente@esfocar.cl", "secret123", "Docente", true
        );

        estudiantePendiente = new Usuario(
                2L, "Ana", "Gómez", "12345678-K",
                "20/08/2001", "ana@esfocar.cl", "clave123", "Estudiante", false
        );
    }

    @Test
    @DisplayName("registrar: guarda Estudiante normalizando RUT y correo en PostgreSQL")
    void testRegistrarEstudianteExitoso() {
        RegistroRequest req = new RegistroRequest(
                " Ana ", " Gómez ", " 12.345.678-k ",
                "20/08/2001", " ANA@ESFOCAR.CL ", "clave123", "Estudiante"
        );

        when(usuarioRepository.existsByCorreoIgnoreCase("ana@esfocar.cl")).thenReturn(false);
        when(usuarioRepository.existsByRutIgnoreCase("12345678-K")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(2L);
            return u;
        });

        UsuarioResponse res = usuarioService.registrar(req);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario persistido = captor.getValue();

        assertEquals("12345678-K", persistido.getRut());
        assertEquals("ana@esfocar.cl", persistido.getCorreo());
        assertEquals("Estudiante", persistido.getRol());
        assertFalse(persistido.getCuentaActiva());

        assertEquals(2L, res.id());
        assertEquals("12345678-K", res.rut());
        assertEquals("ana@esfocar.cl", res.correo());
    }

    @Test
    @DisplayName("registrar: guarda Docente sin RUT (rut = null) y normaliza rol")
    void testRegistrarDocenteSinRutExitoso() {
        RegistroRequest req = new RegistroRequest(
                "Carlos", "Muñoz", "   ",
                "10/05/1985", "carlos@esfocar.cl", "secret123", "docente"
        );

        when(usuarioRepository.existsByCorreoIgnoreCase("carlos@esfocar.cl")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        UsuarioResponse res = usuarioService.registrar(req);

        assertEquals(10L, res.id());
        assertNull(res.rut());
        assertEquals("Docente", res.rol());
        assertFalse(res.cuentaActiva());
        verify(usuarioRepository, never()).existsByRutIgnoreCase(any());
    }

    @Test
    @DisplayName("registrar: guarda Docente con RUT normalizado")
    void testRegistrarDocenteConRutExitoso() {
        RegistroRequest req = new RegistroRequest(
                "Carlos", "Muñoz", "11.222.333-k",
                "10/05/1985", "carlos@esfocar.cl", "secret123", "Docente"
        );

        when(usuarioRepository.existsByCorreoIgnoreCase("carlos@esfocar.cl")).thenReturn(false);
        when(usuarioRepository.existsByRutIgnoreCase("11222333-K")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(11L);
            return u;
        });

        UsuarioResponse res = usuarioService.registrar(req);

        assertEquals("11222333-K", res.rut());
    }

    @Test
    @DisplayName("registrar: rechaza RUT duplicado con RecursoDuplicadoException (409)")
    void testRegistrarRutDuplicadoLanzaConflicto() {
        RegistroRequest req = new RegistroRequest(
                "Pedro", "Soto", "12.345.678-k",
                "01/01/2000", "pedro@esfocar.cl", "clave123", "Estudiante"
        );

        when(usuarioRepository.existsByCorreoIgnoreCase("pedro@esfocar.cl")).thenReturn(false);
        when(usuarioRepository.existsByRutIgnoreCase("12345678-K")).thenReturn(true);

        RecursoDuplicadoException ex = assertThrows(RecursoDuplicadoException.class,
                () -> usuarioService.registrar(req));

        assertTrue(ex.getMessage().contains("12345678-K"));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("registrar: rechaza correo duplicado con RecursoDuplicadoException (409)")
    void testRegistrarCorreoDuplicadoLanzaConflicto() {
        RegistroRequest req = new RegistroRequest(
                "Pedro", "Soto", "19876543-2",
                "01/01/2000", "DOCENTE@ESFOCAR.CL", "clave123", "Estudiante"
        );

        when(usuarioRepository.existsByCorreoIgnoreCase("docente@esfocar.cl")).thenReturn(true);

        RecursoDuplicadoException ex = assertThrows(RecursoDuplicadoException.class,
                () -> usuarioService.registrar(req));

        assertTrue(ex.getMessage().contains("docente@esfocar.cl"));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("registrar: exige RUT obligatorio para Estudiante y rechaza rol inválido")
    void testRegistrarValidacionesRolYRut() {
        RegistroRequest sinRut = new RegistroRequest(
                "Ana", "Gómez", "", "20/08/2001", "ana@esfocar.cl", "clave123", "Estudiante"
        );
        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrar(sinRut));

        RegistroRequest rutInvalido = new RegistroRequest(
                "Ana", "Gómez", "123-abc", "20/08/2001", "ana@esfocar.cl", "clave123", "Estudiante"
        );
        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrar(rutInvalido));

        RegistroRequest rolAdmin = new RegistroRequest(
                "Admin", "User", null, "01/01/1990", "admin2@esfocar.cl", "clave123", "Admin"
        );
        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrar(rolAdmin));

        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrar(null));
    }

    @Test
    @DisplayName("login: permite ingreso a cuenta activa y a Admin; bloquea cuenta pendiente y credenciales inválidas")
    void testLoginCasos() {
        when(usuarioRepository.findByCorreoIgnoreCase("docente@esfocar.cl"))
                .thenReturn(Optional.of(docenteActivo));
        UsuarioResponse ok = usuarioService.login(new LoginRequest(" DOCENTE@esfocar.cl ", "secret123"));
        assertEquals("Docente", ok.rol());

        when(usuarioRepository.findByCorreoIgnoreCase("ana@esfocar.cl"))
                .thenReturn(Optional.of(estudiantePendiente));
        assertThrows(IllegalStateException.class,
                () -> usuarioService.login(new LoginRequest("ana@esfocar.cl", "clave123")));

        Usuario adminInactivo = new Usuario(99L, "Admin", "Root", null, "01/01/1990",
                "admin@esfocar.cl", "123456", "Admin", false);
        when(usuarioRepository.findByCorreoIgnoreCase("admin@esfocar.cl"))
                .thenReturn(Optional.of(adminInactivo));
        assertEquals("Admin", usuarioService.login(new LoginRequest("admin@esfocar.cl", "123456")).rol());

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.login(new LoginRequest("docente@esfocar.cl", "incorrecta")));

        when(usuarioRepository.findByCorreoIgnoreCase("nadie@esfocar.cl"))
                .thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.login(new LoginRequest("nadie@esfocar.cl", "123456")));
    }

    @Test
    @DisplayName("listarTodos, obtenerPorId, listarPendientes y listarPorRol")
    void testConsultasUsuarios() {
        when(usuarioRepository.findAll()).thenReturn(List.of(docenteActivo, estudiantePendiente));
        assertEquals(2, usuarioService.listarTodos().size());

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(docenteActivo));
        assertEquals("Carlos", usuarioService.obtenerPorId(1L).nombre());

        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> usuarioService.obtenerPorId(99L));

        when(usuarioRepository.findByCuentaActivaFalse()).thenReturn(List.of(estudiantePendiente));
        assertEquals(1, usuarioService.listarPendientes().size());

        when(usuarioRepository.findByRol("Docente")).thenReturn(List.of(docenteActivo));
        assertEquals(1, usuarioService.listarPorRol("docente").size());
    }

    @Test
    @DisplayName("aprobarCuenta, actualizarRol y eliminar")
    void testAdministracionUsuarios() {
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(estudiantePendiente));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        UsuarioResponse aprobada = usuarioService.aprobarCuenta(2L);
        assertTrue(aprobada.cuentaActiva());

        UsuarioResponse rolCambiado = usuarioService.actualizarRol(2L, new ActualizarRolRequest("docente"));
        assertEquals("Docente", rolCambiado.rol());

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.actualizarRol(2L, new ActualizarRolRequest("SuperUser")));

        when(usuarioRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> usuarioService.aprobarCuenta(999L));
        assertThrows(EntityNotFoundException.class,
                () -> usuarioService.actualizarRol(999L, new ActualizarRolRequest("Docente")));

        when(usuarioRepository.existsById(2L)).thenReturn(true);
        usuarioService.eliminar(2L);
        verify(usuarioRepository).deleteById(2L);

        when(usuarioRepository.existsById(999L)).thenReturn(false);
        assertThrows(EntityNotFoundException.class, () -> usuarioService.eliminar(999L));
    }
}
