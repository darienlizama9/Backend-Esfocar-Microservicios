package cl.esfocar.backend_esfocar.controller;

import cl.esfocar.backend_esfocar.dto.DocumentoRequest;
import cl.esfocar.backend_esfocar.dto.DocumentoResponse;
import cl.esfocar.backend_esfocar.exception.GlobalExceptionHandler;
import cl.esfocar.backend_esfocar.service.DocumentoService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DocumentoControllerTest {

    @Mock
    private DocumentoService documentoService;

    @InjectMocks
    private DocumentoController documentoController;

    private MockMvc mockMvc;
    private DocumentoResponse documentoResponse;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(documentoController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        documentoResponse = new DocumentoResponse(
                1L, "Pauta.pdf", "PDF",
                "https://storage.esfocar.cl/pauta.pdf", LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("CRUD completo de /api/documentos")
    void testCrudDocumentos() throws Exception {
        when(documentoService.crear(any(DocumentoRequest.class))).thenReturn(documentoResponse);
        when(documentoService.listarTodos()).thenReturn(List.of(documentoResponse));
        when(documentoService.obtenerPorId(1L)).thenReturn(documentoResponse);
        when(documentoService.actualizar(eq(1L), any(DocumentoRequest.class))).thenReturn(documentoResponse);

        String body = """
                {
                  "nombreArchivo": "Pauta.pdf",
                  "tipoArchivo": "PDF",
                  "rutaUri": "https://storage.esfocar.cl/pauta.pdf"
                }
                """;

        mockMvc.perform(post("/api/documentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombreArchivo").value("Pauta.pdf"));

        mockMvc.perform(get("/api/documentos")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(1));
        mockMvc.perform(get("/api/documentos/1")).andExpect(status().isOk()).andExpect(jsonPath("$.tipoArchivo").value("PDF"));

        mockMvc.perform(put("/api/documentos/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        doNothing().when(documentoService).eliminar(1L);
        mockMvc.perform(delete("/api/documentos/1")).andExpect(status().isNoContent());

        when(documentoService.obtenerPorId(99L)).thenThrow(new EntityNotFoundException("No encontrado"));
        mockMvc.perform(get("/api/documentos/99")).andExpect(status().isNotFound());
    }
}
