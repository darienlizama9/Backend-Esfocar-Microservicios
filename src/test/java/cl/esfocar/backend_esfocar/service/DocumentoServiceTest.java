package cl.esfocar.backend_esfocar.service;

import cl.esfocar.backend_esfocar.dto.DocumentoRequest;
import cl.esfocar.backend_esfocar.dto.DocumentoResponse;
import cl.esfocar.backend_esfocar.model.Documento;
import cl.esfocar.backend_esfocar.repository.DocumentoRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentoServiceTest {

    @Mock
    private DocumentoRepository documentoRepository;

    @InjectMocks
    private DocumentoService documentoService;

    private Documento documentoMock;

    @BeforeEach
    void setUp() {
        documentoMock = new Documento(
                1L,
                "Rubrica_Control_Identidad.pdf",
                "PDF",
                "https://storage.esfocar.cl/docs/rubrica.pdf",
                LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("crear: guarda documento PDF normalizando espacios")
    void testCrearDocumento() {
        DocumentoRequest req = new DocumentoRequest(
                "  Rubrica_Control_Identidad.pdf ",
                " PDF ",
                " https://storage.esfocar.cl/docs/rubrica.pdf "
        );

        when(documentoRepository.save(any(Documento.class))).thenAnswer(inv -> {
            Documento d = inv.getArgument(0);
            d.setId(1L);
            d.prePersist();
            return d;
        });

        DocumentoResponse res = documentoService.crear(req);

        assertEquals(1L, res.id());
        assertEquals("Rubrica_Control_Identidad.pdf", res.nombreArchivo());
        assertEquals("PDF", res.tipoArchivo());
        assertEquals("https://storage.esfocar.cl/docs/rubrica.pdf", res.rutaUri());
        assertNotNull(res.fechaSubida());
    }

    @Test
    @DisplayName("listarTodos y obtenerPorId")
    void testListarYObtenerPorId() {
        when(documentoRepository.findAll()).thenReturn(List.of(documentoMock));
        assertEquals(1, documentoService.listarTodos().size());

        when(documentoRepository.findById(1L)).thenReturn(Optional.of(documentoMock));
        assertEquals("Rubrica_Control_Identidad.pdf", documentoService.obtenerPorId(1L).nombreArchivo());

        when(documentoRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> documentoService.obtenerPorId(99L));
    }

    @Test
    @DisplayName("actualizar y eliminar documento")
    void testActualizarYEliminar() {
        DocumentoRequest req = new DocumentoRequest("Nuevo.pdf", "PDF", "https://storage.esfocar.cl/nuevo.pdf");

        when(documentoRepository.findById(1L)).thenReturn(Optional.of(documentoMock));
        when(documentoRepository.save(any(Documento.class))).thenAnswer(inv -> inv.getArgument(0));

        DocumentoResponse actualizado = documentoService.actualizar(1L, req);
        assertEquals("Nuevo.pdf", actualizado.nombreArchivo());

        when(documentoRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> documentoService.actualizar(99L, req));

        when(documentoRepository.existsById(1L)).thenReturn(true);
        documentoService.eliminar(1L);
        verify(documentoRepository).deleteById(1L);

        when(documentoRepository.existsById(99L)).thenReturn(false);
        assertThrows(EntityNotFoundException.class, () -> documentoService.eliminar(99L));
    }
}
