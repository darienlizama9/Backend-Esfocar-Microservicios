package cl.esfocar.backend_esfocar.service;

import cl.esfocar.backend_esfocar.model.Documento;
import cl.esfocar.backend_esfocar.model.EvaluacionAlumno;
import cl.esfocar.backend_esfocar.model.PlantillaRubrica;
import cl.esfocar.backend_esfocar.repository.DocumentoRepository;
import cl.esfocar.backend_esfocar.repository.EvaluacionAlumnoRepository;
import cl.esfocar.backend_esfocar.repository.PlantillaRubricaRepository;
import cl.esfocar.backend_esfocar.util.RutUtils;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RubricaEvaluacionServiceTest {

    @Mock
    private PlantillaRubricaRepository plantillaRepo;

    @Mock
    private EvaluacionAlumnoRepository evaluacionRepo;

    @Mock
    private DocumentoRepository documentoRepo;

    @InjectMocks
    private RubricaEvaluacionService service;

    private PlantillaRubrica plantillaMock;
    private Documento documentoPdfMock;

    @BeforeEach
    void setUp() {
        plantillaMock = new PlantillaRubrica();
        plantillaMock.setId(10L);
        plantillaMock.setTitulo("Evaluación de Tiro Policial");
        plantillaMock.setTipo("Individual");
        plantillaMock.setCriterio1Nombre("Postura");
        plantillaMock.setCriterio2Nombre("Precisión");
        plantillaMock.setCriterio3Nombre("Seguridad");
        plantillaMock.setCriterio4Nombre("Tiempo");
        plantillaMock.setPuntajeMaximo(20.0);
        plantillaMock.setOrigenRubrica("PLANTILLA");

        documentoPdfMock = new Documento();
        documentoPdfMock.setId(50L);
        documentoPdfMock.setNombreArchivo("Pauta_Tiro_2026.pdf");
        documentoPdfMock.setTipoArchivo("PDF");
        documentoPdfMock.setRutaUri("https://storage.esfocar.cl/rubricas/pauta_tiro_2026.pdf");
    }

    @Test
    @DisplayName("Normalización de RUT: Limpia puntos, espacios y convierte k a K")
    void testRutUtilsNormalizar() {
        assertEquals("12345678-K", RutUtils.normalizarRut(" 12.345.678-k "));
        assertEquals("12345678-9", RutUtils.normalizarRut("12.345.678-9"));
        assertEquals("12345678-K", RutUtils.normalizarRut("12345678k"));
        assertEquals("9876543-K", RutUtils.normalizarRut("9.876.543-k"));
        assertEquals("9876543-2", RutUtils.normalizarRut("98765432"));
        assertNull(RutUtils.normalizarRut(null));
    }

    @Test
    @DisplayName("crearPlantilla: aplica defaults en plantilla manual y completa metadatos desde Documento PDF")
    void testCrearPlantillaNormalYPdf() {
        when(plantillaRepo.save(any(PlantillaRubrica.class))).thenAnswer(inv -> {
            PlantillaRubrica p = inv.getArgument(0);
            if (p.getId() == null) p.setId(1L);
            return p;
        });

        PlantillaRubrica manual = new PlantillaRubrica();
        manual.setTitulo("Rúbrica Patrullaje");
        PlantillaRubrica guardadaManual = service.crearPlantilla(manual);
        assertEquals("PLANTILLA", guardadaManual.getOrigenRubrica());
        assertEquals("Individual", guardadaManual.getTipo());
        assertEquals(20.0, guardadaManual.getPuntajeMaximo());
        assertEquals("Criterio 1", guardadaManual.getCriterio1Nombre());

        when(documentoRepo.findById(50L)).thenReturn(Optional.of(documentoPdfMock));
        PlantillaRubrica desdePdf = new PlantillaRubrica();
        desdePdf.setDocumentoId(50L);

        PlantillaRubrica guardadaPdf = service.crearPlantilla(desdePdf);
        assertEquals("PDF", guardadaPdf.getOrigenRubrica());
        assertEquals("Pauta_Tiro_2026.pdf", guardadaPdf.getArchivoPdfNombre());
        assertEquals("https://storage.esfocar.cl/rubricas/pauta_tiro_2026.pdf", guardadaPdf.getArchivoPdfUri());
        assertEquals("Pauta_Tiro_2026.pdf", guardadaPdf.getTitulo());

        when(documentoRepo.findById(999L)).thenReturn(Optional.empty());
        PlantillaRubrica docInexistente = new PlantillaRubrica();
        docInexistente.setDocumentoId(999L);
        assertThrows(EntityNotFoundException.class, () -> service.crearPlantilla(docInexistente));
    }

    @Test
    @DisplayName("listarPlantillas, listarPlantillasPorOrigen, obtenerPlantillaPorId, actualizarPlantilla y eliminarPlantilla")
    void testCrudPlantillas() {
        when(plantillaRepo.findAll()).thenReturn(List.of(plantillaMock));
        assertEquals(1, service.listarPlantillas().size());

        when(plantillaRepo.findByOrigenRubricaIgnoreCase("PDF")).thenReturn(List.of());
        assertTrue(service.listarPlantillasPorOrigen("PDF").isEmpty());

        when(plantillaRepo.findById(10L)).thenReturn(Optional.of(plantillaMock));
        assertEquals("Evaluación de Tiro Policial", service.obtenerPlantillaPorId(10L).getTitulo());

        when(plantillaRepo.findById(99L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.obtenerPlantillaPorId(99L));

        PlantillaRubrica cambios = new PlantillaRubrica();
        cambios.setTitulo("Tiro Actualizado");
        cambios.setPuntajeMaximo(40.0);
        cambios.setArchivoPdfNombre("nuevo.pdf");
        cambios.setArchivoPdfUri("content://nuevo.pdf");
        when(plantillaRepo.save(any(PlantillaRubrica.class))).thenAnswer(inv -> inv.getArgument(0));

        PlantillaRubrica actualizada = service.actualizarPlantilla(10L, cambios);
        assertEquals("Tiro Actualizado", actualizada.getTitulo());
        assertEquals(40.0, actualizada.getPuntajeMaximo());
        assertEquals("PDF", actualizada.getOrigenRubrica());

        assertThrows(EntityNotFoundException.class, () -> service.actualizarPlantilla(99L, cambios));

        when(plantillaRepo.existsById(10L)).thenReturn(true);
        service.eliminarPlantilla(10L);
        verify(plantillaRepo).deleteById(10L);

        when(plantillaRepo.existsById(99L)).thenReturn(false);
        assertThrows(EntityNotFoundException.class, () -> service.eliminarPlantilla(99L));
    }

    @Test
    @DisplayName("evaluarAlumno: resuelve plantilla por defecto cuando id es nulo y BD está vacía")
    void testEvaluarAlumnoSinPlantillaCreaPorDefecto() {
        when(plantillaRepo.findAll()).thenReturn(Collections.emptyList());
        when(plantillaRepo.save(any(PlantillaRubrica.class))).thenAnswer(invocation -> {
            PlantillaRubrica p = invocation.getArgument(0);
            p.setId(1L);
            return p;
        });
        when(evaluacionRepo.save(any(EvaluacionAlumno.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EvaluacionAlumno req = new EvaluacionAlumno();
        req.setRutAlumno("12.345.678-k");
        req.setNombreAlumno("Juan");
        req.setApellidoAlumno("Perez");
        req.setPuntaje1(5.0);
        req.setPuntaje2(5.0);
        req.setPuntaje3(5.0);
        req.setPuntaje4(5.0);

        EvaluacionAlumno guardada = service.evaluarAlumno(req);

        assertNotNull(guardada.getPlantillaRubricaId());
        assertEquals("12345678-K", guardada.getRutAlumno());
        assertEquals(7.00, guardada.getNotaFinal());
        assertEquals("APROBADO", guardada.getEstado());
        assertEquals("PLANTILLA", guardada.getOrigenRubrica());
        assertNotNull(guardada.getFeedbackDocente());
    }

    @Test
    @DisplayName("evaluarAlumno: acepta modelo Rubrica de Android con solo 'nota' y deduce puntajes")
    void testEvaluarAlumnoConSoloNotaDesdeAndroid() {
        when(plantillaRepo.findAll()).thenReturn(List.of(plantillaMock));
        when(evaluacionRepo.save(any(EvaluacionAlumno.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EvaluacionAlumno req = new EvaluacionAlumno();
        req.setRutAlumno("19.876.543-2");
        req.setTitulo("Evaluación de Tiro Policial");
        req.setNota(5.5);
        req.setFeedback("Buen tiro");

        EvaluacionAlumno guardada = service.evaluarAlumno(req);

        assertEquals("19876543-2", guardada.getRutAlumno());
        assertEquals(10L, guardada.getPlantillaRubricaId());
        assertEquals(5.50, guardada.getNotaFinal());
        assertEquals(5.50, guardada.getNota());
        assertEquals("APROBADO", guardada.getEstado());
        assertEquals("Buen tiro", guardada.getFeedbackDocente());
        assertTrue(guardada.getPuntaje1() > 0.0);
    }

    @Test
    @DisplayName("evaluarAlumno: soporta evaluación vinculada a rúbrica PDF con nota a 2 decimales y estado REPROBADO/APROBADO")
    void testEvaluarAlumnoConRubricaPdf() {
        when(documentoRepo.findById(50L)).thenReturn(Optional.of(documentoPdfMock));
        when(plantillaRepo.findFirstByDocumentoId(50L)).thenReturn(Optional.empty());
        when(plantillaRepo.save(any(PlantillaRubrica.class))).thenAnswer(inv -> {
            PlantillaRubrica p = inv.getArgument(0);
            p.setId(55L);
            return p;
        });
        when(evaluacionRepo.save(any(EvaluacionAlumno.class))).thenAnswer(inv -> inv.getArgument(0));

        EvaluacionAlumno req = new EvaluacionAlumno();
        req.setRutAlumno("15432198k");
        req.setNombreAlumno("María");
        req.setApellidoAlumno("Rojas");
        req.setDocumentoId(50L);
        req.setPuntaje1(2.0);
        req.setPuntaje2(2.0);
        req.setPuntaje3(2.0);
        req.setPuntaje4(2.0); // 8 / 20 -> 1 + 0.4 * 6 = 3.40 -> REPROBADO

        EvaluacionAlumno guardada = service.evaluarAlumno(req);

        assertEquals("15432198-K", guardada.getRutAlumno());
        assertEquals(55L, guardada.getPlantillaRubricaId());
        assertEquals(50L, guardada.getDocumentoId());
        assertEquals("PDF", guardada.getOrigenRubrica());
        assertEquals("Pauta_Tiro_2026.pdf", guardada.getArchivoPdfNombre());
        assertEquals("https://storage.esfocar.cl/rubricas/pauta_tiro_2026.pdf", guardada.getArchivoPdfUri());
        assertEquals(3.40, guardada.getNotaFinal());
        assertEquals("REPROBADO", guardada.getEstado());
        assertTrue(guardada.getFeedbackDocente().contains("3.40"));
    }

    @Test
    @DisplayName("evaluarAlumno: exige RUT obligatorio y redondea nota a 2 decimales")
    void testEvaluarAlumnoValidacionesYRedondeo() {
        EvaluacionAlumno sinRut = new EvaluacionAlumno();
        assertThrows(IllegalArgumentException.class, () -> service.evaluarAlumno(sinRut));

        when(plantillaRepo.findById(10L)).thenReturn(Optional.of(plantillaMock));
        when(evaluacionRepo.save(any(EvaluacionAlumno.class))).thenAnswer(inv -> inv.getArgument(0));

        EvaluacionAlumno req = new EvaluacionAlumno();
        req.setPlantillaRubricaId(10L);
        req.setRutAlumno("18123456-7");
        req.setPuntaje1(4.25);
        req.setPuntaje2(4.25);
        req.setPuntaje3(4.25);
        req.setPuntaje4(4.25); // 17 / 20 = 6.10

        EvaluacionAlumno res = service.evaluarAlumno(req);
        assertEquals(6.10, res.getNotaFinal());
        assertEquals("APROBADO", res.getEstado());
    }

    @Test
    @DisplayName("listarEvaluaciones, listarEvaluacionesPorOrigen, obtenerEvaluacionPorId, actualizarEvaluacion y eliminarEvaluacion")
    void testCrudEvaluaciones() {
        EvaluacionAlumno existente = new EvaluacionAlumno();
        existente.setId(7L);
        existente.setPlantillaRubricaId(10L);
        existente.setTituloRubrica("Evaluación de Tiro Policial");
        existente.setNombreAlumno("Juan");
        existente.setApellidoAlumno("Perez");
        existente.setRutAlumno("12345678-K");
        existente.setPuntaje1(3.0);
        existente.setPuntaje2(3.0);
        existente.setPuntaje3(3.0);
        existente.setPuntaje4(3.0);
        existente.setNotaFinal(4.60);
        existente.setEstado("APROBADO");

        when(evaluacionRepo.findAll()).thenReturn(List.of(existente));
        assertEquals(1, service.listarEvaluaciones().size());

        when(evaluacionRepo.findByOrigenRubricaIgnoreCase("PDF")).thenReturn(List.of());
        assertTrue(service.listarEvaluacionesPorOrigen("PDF").isEmpty());

        when(evaluacionRepo.findById(7L)).thenReturn(Optional.of(existente));
        assertEquals(4.60, service.obtenerEvaluacionPorId(7L).getNotaFinal());

        when(evaluacionRepo.findById(999L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.obtenerEvaluacionPorId(999L));

        when(plantillaRepo.findById(10L)).thenReturn(Optional.of(plantillaMock));
        when(evaluacionRepo.save(any(EvaluacionAlumno.class))).thenAnswer(inv -> inv.getArgument(0));

        EvaluacionAlumno cambios = new EvaluacionAlumno();
        cambios.setPuntaje1(5.0);
        cambios.setPuntaje2(5.0);
        cambios.setPuntaje3(5.0);
        cambios.setPuntaje4(5.0);
        cambios.setFeedbackDocente("Excelente corrección");

        EvaluacionAlumno actualizada = service.actualizarEvaluacion(7L, cambios);
        assertEquals(7.00, actualizada.getNotaFinal());
        assertEquals("APROBADO", actualizada.getEstado());
        assertEquals("Excelente corrección", actualizada.getFeedbackDocente());

        when(evaluacionRepo.existsById(7L)).thenReturn(true);
        service.eliminarEvaluacion(7L);
        verify(evaluacionRepo).deleteById(7L);

        when(evaluacionRepo.existsById(999L)).thenReturn(false);
        assertThrows(EntityNotFoundException.class, () -> service.eliminarEvaluacion(999L));
    }

    @Test
    @DisplayName("listarPorRutAlumno: normaliza RUT de búsqueda y consulta fallback si es necesario")
    void testListarPorRutAlumnoNormalizacionYFallback() {
        assertTrue(service.listarPorRutAlumno("   ").isEmpty());

        when(evaluacionRepo.findByRutAlumno("12345678-K")).thenReturn(Collections.emptyList());
        when(evaluacionRepo.findByRutAlumnoIgnoreCase("12345678-K")).thenReturn(Collections.emptyList());

        EvaluacionAlumno legacy = new EvaluacionAlumno();
        legacy.setId(99L);
        legacy.setRutAlumno("12.345.678-k");
        legacy.setNotaFinal(6.0);

        when(evaluacionRepo.buscarPorRutFlexible("12345678-K", "12345678K", "12.345.678-k"))
                .thenReturn(List.of(legacy));

        List<EvaluacionAlumno> res = service.listarPorRutAlumno("12.345.678-k");

        assertEquals(1, res.size());
        assertEquals(6.0, res.get(0).getNotaFinal());
    }
}
