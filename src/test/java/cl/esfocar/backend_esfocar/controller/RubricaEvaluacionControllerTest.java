package cl.esfocar.backend_esfocar.controller;

import cl.esfocar.backend_esfocar.exception.GlobalExceptionHandler;
import cl.esfocar.backend_esfocar.model.EvaluacionAlumno;
import cl.esfocar.backend_esfocar.model.PlantillaRubrica;
import cl.esfocar.backend_esfocar.service.RubricaEvaluacionService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class RubricaEvaluacionControllerTest {

    @Mock
    private RubricaEvaluacionService service;

    @InjectMocks
    private RubricaEvaluacionController controller;

    private MockMvc mockMvc;
    private PlantillaRubrica plantilla;
    private EvaluacionAlumno evaluacion;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        plantilla = new PlantillaRubrica();
        plantilla.setId(1L);
        plantilla.setTitulo("Rúbrica PDF Tiro");
        plantilla.setTipo("Individual");
        plantilla.setOrigenRubrica("PDF");
        plantilla.setDocumentoId(50L);
        plantilla.setArchivoPdfNombre("tiro.pdf");
        plantilla.setArchivoPdfUri("https://storage.esfocar.cl/tiro.pdf");
        plantilla.setPuntajeMaximo(20.0);

        evaluacion = new EvaluacionAlumno();
        evaluacion.setId(10L);
        evaluacion.setPlantillaRubricaId(1L);
        evaluacion.setTituloRubrica("Rúbrica PDF Tiro");
        evaluacion.setNombreAlumno("Juan");
        evaluacion.setApellidoAlumno("Perez");
        evaluacion.setRutAlumno("12345678-K");
        evaluacion.setNotaFinal(6.10);
        evaluacion.setEstado("APROBADO");
        evaluacion.setFeedbackDocente("Buen desempeño");
        evaluacion.setOrigenRubrica("PDF");
        evaluacion.setDocumentoId(50L);
    }

    @Test
    @DisplayName("Endpoints CRUD de plantillas y filtro /plantillas/pdf")
    void testPlantillasEndpoints() throws Exception {
        when(service.crearPlantilla(any(PlantillaRubrica.class))).thenReturn(plantilla);
        when(service.listarPlantillas()).thenReturn(List.of(plantilla));
        when(service.listarPlantillasPorOrigen("PDF")).thenReturn(List.of(plantilla));
        when(service.obtenerPlantillaPorId(1L)).thenReturn(plantilla);
        when(service.actualizarPlantilla(eq(1L), any(PlantillaRubrica.class))).thenReturn(plantilla);

        String body = """
                {
                  "titulo": "Rúbrica PDF Tiro",
                  "documentoId": 50,
                  "archivoPdfNombre": "tiro.pdf",
                  "archivoPdfUri": "https://storage.esfocar.cl/tiro.pdf"
                }
                """;

        mockMvc.perform(post("/api/rubricas/plantillas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.origenRubrica").value("PDF"));

        mockMvc.perform(get("/api/rubricas/plantillas")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(1));
        mockMvc.perform(get("/api/rubricas/plantillas/pdf")).andExpect(status().isOk()).andExpect(jsonPath("$[0].archivoPdfNombre").value("tiro.pdf"));
        mockMvc.perform(get("/api/rubricas/plantillas/1")).andExpect(status().isOk()).andExpect(jsonPath("$.titulo").value("Rúbrica PDF Tiro"));

        mockMvc.perform(put("/api/rubricas/plantillas/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        doNothing().when(service).eliminarPlantilla(1L);
        mockMvc.perform(delete("/api/rubricas/plantillas/1")).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Endpoints de evaluaciones (POST evaluar, GET, GET /pdf, PUT, DELETE y GET /alumno/{rut})")
    void testEvaluacionesEndpoints() throws Exception {
        when(service.evaluarAlumno(any(EvaluacionAlumno.class))).thenReturn(evaluacion);
        when(service.listarEvaluaciones()).thenReturn(List.of(evaluacion));
        when(service.listarEvaluacionesPorOrigen("PDF")).thenReturn(List.of(evaluacion));
        when(service.obtenerEvaluacionPorId(10L)).thenReturn(evaluacion);
        when(service.actualizarEvaluacion(eq(10L), any(EvaluacionAlumno.class))).thenReturn(evaluacion);
        when(service.listarPorRutAlumno("12.345.678-k")).thenReturn(List.of(evaluacion));

        String body = """
                {
                  "rutAlumno": "12.345.678-k",
                  "nombreAlumno": "Juan",
                  "apellidoAlumno": "Perez",
                  "documentoId": 50,
                  "puntaje1": 4.25,
                  "puntaje2": 4.25,
                  "puntaje3": 4.25,
                  "puntaje4": 4.25,
                  "feedbackDocente": "Buen desempeño"
                }
                """;

        mockMvc.perform(post("/api/rubricas/evaluar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notaFinal").value(6.10))
                .andExpect(jsonPath("$.estado").value("APROBADO"));

        mockMvc.perform(get("/api/rubricas/evaluaciones")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(10));
        mockMvc.perform(get("/api/rubricas/evaluaciones/pdf")).andExpect(status().isOk()).andExpect(jsonPath("$[0].origenRubrica").value("PDF"));
        mockMvc.perform(get("/api/rubricas/evaluaciones/10")).andExpect(status().isOk()).andExpect(jsonPath("$.rutAlumno").value("12345678-K"));

        mockMvc.perform(put("/api/rubricas/evaluaciones/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rubricas/alumno/12.345.678-k"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].notaFinal").value(6.10));

        doNothing().when(service).eliminarEvaluacion(10L);
        mockMvc.perform(delete("/api/rubricas/evaluaciones/10")).andExpect(status().isNoContent());

        when(service.obtenerEvaluacionPorId(999L)).thenThrow(new EntityNotFoundException("Evaluación no encontrada"));
        mockMvc.perform(get("/api/rubricas/evaluaciones/999")).andExpect(status().isNotFound());
    }
}
