package cl.esfocar.backend_esfocar.service;

import cl.esfocar.backend_esfocar.model.Documento;
import cl.esfocar.backend_esfocar.model.EvaluacionAlumno;
import cl.esfocar.backend_esfocar.model.PlantillaRubrica;
import cl.esfocar.backend_esfocar.repository.DocumentoRepository;
import cl.esfocar.backend_esfocar.repository.EvaluacionAlumnoRepository;
import cl.esfocar.backend_esfocar.repository.PlantillaRubricaRepository;
import cl.esfocar.backend_esfocar.util.RutUtils;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Lógica de negocio robusta para Rúbricas (creadas en el sistema o basadas en PDF)
 * y Evaluaciones de alumnos.
 */
@Service
public class RubricaEvaluacionService {

    private final PlantillaRubricaRepository plantillaRepo;
    private final EvaluacionAlumnoRepository evaluacionRepo;
    private final DocumentoRepository documentoRepo;

    public RubricaEvaluacionService(PlantillaRubricaRepository plantillaRepo,
                                    EvaluacionAlumnoRepository evaluacionRepo) {
        this(plantillaRepo, evaluacionRepo, null);
    }

    @Autowired
    public RubricaEvaluacionService(PlantillaRubricaRepository plantillaRepo,
                                    EvaluacionAlumnoRepository evaluacionRepo,
                                    DocumentoRepository documentoRepo) {
        this.plantillaRepo = plantillaRepo;
        this.evaluacionRepo = evaluacionRepo;
        this.documentoRepo = documentoRepo;
    }

    // ── CRUD Plantillas ───────────────────────────────────────────────────────

    @Transactional
    public PlantillaRubrica crearPlantilla(PlantillaRubrica plantilla) {
        enriquecerPlantillaConDocumentoPdf(plantilla);

        if (plantilla.getPuntajeMaximo() == null || plantilla.getPuntajeMaximo() <= 0) {
            plantilla.setPuntajeMaximo(20.0);
        }
        if (plantilla.getTipo() == null || plantilla.getTipo().isBlank()) {
            plantilla.setTipo("Individual");
        }
        boolean esPdf = tieneDatosPdf(plantilla.getDocumentoId(), plantilla.getArchivoPdfNombre(), plantilla.getArchivoPdfUri());
        if (plantilla.getOrigenRubrica() == null || plantilla.getOrigenRubrica().isBlank()) {
            plantilla.setOrigenRubrica(esPdf ? "PDF" : "PLANTILLA");
        }
        if (esPdf && (plantilla.getTipoArchivoPdf() == null || plantilla.getTipoArchivoPdf().isBlank())) {
            plantilla.setTipoArchivoPdf("PDF");
        }
        if (plantilla.getTitulo() == null || plantilla.getTitulo().isBlank()) {
            plantilla.setTitulo(esPdf && plantilla.getArchivoPdfNombre() != null && !plantilla.getArchivoPdfNombre().isBlank()
                    ? plantilla.getArchivoPdfNombre().trim()
                    : "Rúbrica de Evaluación");
        }
        completarCriteriosPorDefecto(plantilla);
        return plantillaRepo.save(plantilla);
    }

    @Transactional(readOnly = true)
    public List<PlantillaRubrica> listarPlantillas() {
        return plantillaRepo.findAll();
    }

    @Transactional(readOnly = true)
    public List<PlantillaRubrica> listarPlantillasPorOrigen(String origen) {
        return plantillaRepo.findByOrigenRubricaIgnoreCase(origen);
    }

    @Transactional(readOnly = true)
    public PlantillaRubrica obtenerPlantillaPorId(Long id) {
        return plantillaRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Plantilla no encontrada con id: " + id));
    }

    @Transactional
    public PlantillaRubrica actualizarPlantilla(Long id, PlantillaRubrica datos) {
        PlantillaRubrica existente = plantillaRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Plantilla no encontrada con id: " + id));

        if (datos.getTitulo() != null && !datos.getTitulo().isBlank()) {
            existente.setTitulo(datos.getTitulo().trim());
        }
        if (datos.getTipo() != null && !datos.getTipo().isBlank()) {
            existente.setTipo(datos.getTipo().trim());
        }
        if (datos.getCriterio1Nombre() != null && !datos.getCriterio1Nombre().isBlank()) {
            existente.setCriterio1Nombre(datos.getCriterio1Nombre());
        }
        if (datos.getCriterio2Nombre() != null && !datos.getCriterio2Nombre().isBlank()) {
            existente.setCriterio2Nombre(datos.getCriterio2Nombre());
        }
        if (datos.getCriterio3Nombre() != null && !datos.getCriterio3Nombre().isBlank()) {
            existente.setCriterio3Nombre(datos.getCriterio3Nombre());
        }
        if (datos.getCriterio4Nombre() != null && !datos.getCriterio4Nombre().isBlank()) {
            existente.setCriterio4Nombre(datos.getCriterio4Nombre());
        }
        if (datos.getPuntajeMaximo() != null && datos.getPuntajeMaximo() > 0) {
            existente.setPuntajeMaximo(datos.getPuntajeMaximo());
        }
        if (datos.getDocumentoId() != null) {
            existente.setDocumentoId(datos.getDocumentoId());
            enriquecerPlantillaConDocumentoPdf(existente);
        }
        if (datos.getArchivoPdfNombre() != null && !datos.getArchivoPdfNombre().isBlank()) {
            existente.setArchivoPdfNombre(datos.getArchivoPdfNombre().trim());
        }
        if (datos.getArchivoPdfUri() != null && !datos.getArchivoPdfUri().isBlank()) {
            existente.setArchivoPdfUri(datos.getArchivoPdfUri().trim());
        }
        if (datos.getTipoArchivoPdf() != null && !datos.getTipoArchivoPdf().isBlank()) {
            existente.setTipoArchivoPdf(datos.getTipoArchivoPdf().trim());
        }
        if (datos.getOrigenRubrica() != null && !datos.getOrigenRubrica().isBlank()) {
            existente.setOrigenRubrica(datos.getOrigenRubrica().trim().toUpperCase());
        } else if (tieneDatosPdf(existente.getDocumentoId(), existente.getArchivoPdfNombre(), existente.getArchivoPdfUri())) {
            existente.setOrigenRubrica("PDF");
        } else if (existente.getOrigenRubrica() == null || existente.getOrigenRubrica().isBlank()) {
            existente.setOrigenRubrica("PLANTILLA");
        }

        return plantillaRepo.save(existente);
    }

    @Transactional
    public void eliminarPlantilla(Long id) {
        if (!plantillaRepo.existsById(id)) {
            throw new EntityNotFoundException("Plantilla no encontrada con id: " + id);
        }
        plantillaRepo.deleteById(id);
    }

    // ── Evaluación de Alumnos ─────────────────────────────────────────────────

    /**
     * Registra una evaluación resolviendo de forma segura la plantilla (creada o basada en PDF),
     * normalizando el RUT chileno, protegiendo puntajes contra NullPointerException
     * y calculando la nota final exacta (escala 1.0 – 7.0 a 2 decimales).
     */
    @Transactional
    public EvaluacionAlumno evaluarAlumno(EvaluacionAlumno evaluacion) {
        if (evaluacion.getRutAlumno() == null || evaluacion.getRutAlumno().isBlank()) {
            throw new IllegalArgumentException("El RUT del alumno es obligatorio para registrar la evaluación.");
        }
        evaluacion.setRutAlumno(RutUtils.normalizarRut(evaluacion.getRutAlumno()));

        evaluacion.setNombreAlumno((evaluacion.getNombreAlumno() == null || evaluacion.getNombreAlumno().isBlank())
                ? "Alumno"
                : evaluacion.getNombreAlumno().trim());
        evaluacion.setApellidoAlumno((evaluacion.getApellidoAlumno() == null || evaluacion.getApellidoAlumno().isBlank())
                ? ""
                : evaluacion.getApellidoAlumno().trim());

        enriquecerEvaluacionConDocumentoPdf(evaluacion);

        String tituloRubrica = resolverTituloEvaluacion(evaluacion);
        PlantillaRubrica plantilla = resolverPlantillaSegura(
                evaluacion.getPlantillaRubricaId(),
                tituloRubrica,
                evaluacion.getDocumentoId(),
                evaluacion.getArchivoPdfNombre(),
                evaluacion.getArchivoPdfUri()
        );

        vincularPlantillaYMetadatosPdf(evaluacion, plantilla);

        double puntajeMax = obtenerPuntajeMaximoSeguro(plantilla);
        boolean todosPuntajesNulos = (evaluacion.getPuntaje1() == null
                && evaluacion.getPuntaje2() == null
                && evaluacion.getPuntaje3() == null
                && evaluacion.getPuntaje4() == null);
        Double notaEntrante = evaluacion.getNotaFinal() != null ? evaluacion.getNotaFinal() : evaluacion.getNota();

        calcularYAplicarNotaYEstado(evaluacion, puntajeMax, todosPuntajesNulos, notaEntrante);

        String feedback = (evaluacion.getFeedbackDocente() != null && !evaluacion.getFeedbackDocente().isBlank())
                ? evaluacion.getFeedbackDocente()
                : evaluacion.getFeedback();
        aplicarFeedbackDocente(evaluacion, feedback);

        if (evaluacion.getFechaEvaluacion() == null) {
            evaluacion.setFechaEvaluacion(LocalDateTime.now());
        }

        return evaluacionRepo.save(evaluacion);
    }

    @Transactional(readOnly = true)
    public List<EvaluacionAlumno> listarEvaluaciones() {
        return evaluacionRepo.findAll();
    }

    @Transactional(readOnly = true)
    public List<EvaluacionAlumno> listarEvaluacionesPorOrigen(String origen) {
        return evaluacionRepo.findByOrigenRubricaIgnoreCase(origen);
    }

    @Transactional(readOnly = true)
    public EvaluacionAlumno obtenerEvaluacionPorId(Long id) {
        return evaluacionRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Evaluación no encontrada con id: " + id));
    }

    @Transactional
    public EvaluacionAlumno actualizarEvaluacion(Long id, EvaluacionAlumno datos) {
        EvaluacionAlumno existente = evaluacionRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Evaluación no encontrada con id: " + id));

        if (datos.getNombreAlumno() != null && !datos.getNombreAlumno().isBlank()) {
            existente.setNombreAlumno(datos.getNombreAlumno().trim());
        }
        if (datos.getApellidoAlumno() != null) {
            existente.setApellidoAlumno(datos.getApellidoAlumno().trim());
        }
        if (datos.getRutAlumno() != null && !datos.getRutAlumno().isBlank()) {
            existente.setRutAlumno(datos.getRutAlumno());
        }

        if (datos.getDocumentoId() != null) {
            existente.setDocumentoId(datos.getDocumentoId());
            enriquecerEvaluacionConDocumentoPdf(existente);
        }
        if (datos.getArchivoPdfNombre() != null && !datos.getArchivoPdfNombre().isBlank()) {
            existente.setArchivoPdfNombre(datos.getArchivoPdfNombre().trim());
        }
        if (datos.getArchivoPdfUri() != null && !datos.getArchivoPdfUri().isBlank()) {
            existente.setArchivoPdfUri(datos.getArchivoPdfUri().trim());
        }
        if (datos.getOrigenRubrica() != null && !datos.getOrigenRubrica().isBlank()) {
            existente.setOrigenRubrica(datos.getOrigenRubrica().trim().toUpperCase());
        }

        String nuevoFeedback = (datos.getFeedbackDocente() != null && !datos.getFeedbackDocente().isBlank())
                ? datos.getFeedbackDocente()
                : datos.getFeedback();
        if (nuevoFeedback != null && !nuevoFeedback.isBlank()) {
            existente.setFeedbackDocente(nuevoFeedback);
            existente.setFeedback(nuevoFeedback);
        }

        boolean datosSinPuntajes = (datos.getPuntaje1() == null && datos.getPuntaje2() == null
                && datos.getPuntaje3() == null && datos.getPuntaje4() == null);

        if (datos.getPuntaje1() != null) existente.setPuntaje1(datos.getPuntaje1());
        if (datos.getPuntaje2() != null) existente.setPuntaje2(datos.getPuntaje2());
        if (datos.getPuntaje3() != null) existente.setPuntaje3(datos.getPuntaje3());
        if (datos.getPuntaje4() != null) existente.setPuntaje4(datos.getPuntaje4());

        Long plantillaId = datos.getPlantillaRubricaId() != null
                ? datos.getPlantillaRubricaId()
                : existente.getPlantillaRubricaId();
        String tituloRubrica = datos.getTituloRubrica() != null && !datos.getTituloRubrica().isBlank()
                ? datos.getTituloRubrica()
                : (datos.getTitulo() != null && !datos.getTitulo().isBlank()
                ? datos.getTitulo()
                : existente.getTituloRubrica());

        PlantillaRubrica plantilla = resolverPlantillaSegura(
                plantillaId,
                tituloRubrica,
                existente.getDocumentoId(),
                existente.getArchivoPdfNombre(),
                existente.getArchivoPdfUri()
        );
        vincularPlantillaYMetadatosPdf(existente, plantilla);

        double puntajeMax = obtenerPuntajeMaximoSeguro(plantilla);
        Double notaDirecta = datos.getNotaFinal() != null ? datos.getNotaFinal() : datos.getNota();

        calcularYAplicarNotaYEstado(existente, puntajeMax, datosSinPuntajes, notaDirecta);
        aplicarFeedbackDocente(existente, existente.getFeedbackDocente());

        return evaluacionRepo.save(existente);
    }

    @Transactional
    public void eliminarEvaluacion(Long id) {
        if (!evaluacionRepo.existsById(id)) {
            throw new EntityNotFoundException("Evaluación no encontrada con id: " + id);
        }
        evaluacionRepo.deleteById(id);
    }

    /**
     * Permite al alumno ver sus evaluaciones buscando por RUT con normalización
     * y fallback tolerante (con/sin puntos, mayúsculas/minúsculas o sin guion).
     */
    @Transactional(readOnly = true)
    public List<EvaluacionAlumno> listarPorRutAlumno(String rut) {
        if (rut == null || rut.isBlank()) {
            return List.of();
        }

        String rutNormalizado = RutUtils.normalizarRut(rut);

        List<EvaluacionAlumno> resultado = evaluacionRepo.findByRutAlumno(rutNormalizado);

        if (resultado.isEmpty()) {
            resultado = evaluacionRepo.findByRutAlumnoIgnoreCase(rutNormalizado);
        }

        if (resultado.isEmpty()) {
            String rutSinPuntosNiGuion = RutUtils.limpiarSinPuntosNiGuion(rut);
            resultado = evaluacionRepo.buscarPorRutFlexible(rutNormalizado, rutSinPuntosNiGuion, rut.trim());
        }

        return resultado;
    }

    // ── Métodos Auxiliares ────────────────────────────────────────────────────

    /**
     * Resuelve de forma infalible una plantilla de rúbrica (creada o vinculada a PDF).
     */
    public PlantillaRubrica resolverPlantillaSegura(Long plantillaId, String tituloRubrica) {
        return resolverPlantillaSegura(plantillaId, tituloRubrica, null, null, null);
    }

    public PlantillaRubrica resolverPlantillaSegura(Long plantillaId,
                                                    String tituloRubrica,
                                                    Long documentoId,
                                                    String archivoPdfNombre,
                                                    String archivoPdfUri) {
        if (plantillaId != null && plantillaId > 0) {
            Optional<PlantillaRubrica> opt = plantillaRepo.findById(plantillaId);
            if (opt.isPresent()) {
                return opt.get();
            }
        }

        if (documentoId != null && documentoId > 0) {
            Optional<PlantillaRubrica> porDocumento = plantillaRepo.findFirstByDocumentoId(documentoId);
            if (porDocumento.isPresent()) {
                return porDocumento.get();
            }
        }

        if (archivoPdfNombre != null && !archivoPdfNombre.isBlank()) {
            Optional<PlantillaRubrica> porPdf = plantillaRepo.findFirstByArchivoPdfNombreIgnoreCase(archivoPdfNombre.trim());
            if (porPdf.isPresent()) {
                return porPdf.get();
            }
        }

        if (tituloRubrica != null && !tituloRubrica.isBlank()) {
            List<PlantillaRubrica> porTitulo = plantillaRepo.findByTituloIgnoreCase(tituloRubrica.trim());
            if (!porTitulo.isEmpty()) {
                return porTitulo.get(0);
            }
        }

        if (tieneDatosPdf(documentoId, archivoPdfNombre, archivoPdfUri)) {
            PlantillaRubrica plantillaPdf = crearPlantillaBase(
                    (tituloRubrica != null && !tituloRubrica.isBlank())
                            ? tituloRubrica.trim()
                            : (archivoPdfNombre != null && !archivoPdfNombre.isBlank()
                            ? archivoPdfNombre.trim()
                            : "Rúbrica PDF de Evaluación")
            );
            plantillaPdf.setOrigenRubrica("PDF");
            plantillaPdf.setDocumentoId(documentoId);
            plantillaPdf.setArchivoPdfNombre(archivoPdfNombre != null ? archivoPdfNombre.trim() : null);
            plantillaPdf.setArchivoPdfUri(archivoPdfUri != null ? archivoPdfUri.trim() : null);
            plantillaPdf.setTipoArchivoPdf("PDF");
            return plantillaRepo.save(plantillaPdf);
        }

        List<PlantillaRubrica> todas = plantillaRepo.findAll();
        if (!todas.isEmpty()) {
            return todas.get(0);
        }

        PlantillaRubrica base = crearPlantillaBase(
                (tituloRubrica != null && !tituloRubrica.isBlank())
                        ? tituloRubrica.trim()
                        : "Rúbrica Base de Evaluación"
        );
        return plantillaRepo.save(base);
    }

    private PlantillaRubrica crearPlantillaBase(String titulo) {
        PlantillaRubrica base = new PlantillaRubrica();
        base.setTitulo(titulo);
        base.setTipo("Individual");
        base.setOrigenRubrica("PLANTILLA");
        base.setCriterio1Nombre("Criterio 1: Desempeño Técnico");
        base.setCriterio2Nombre("Criterio 2: Procedimiento y Seguridad");
        base.setCriterio3Nombre("Criterio 3: Disciplina y Presentación");
        base.setCriterio4Nombre("Criterio 4: Cumplimiento de Objetivos");
        base.setPuntajeMaximo(20.0);
        base.setFechaCreacion(LocalDateTime.now());
        return base;
    }

    private void completarCriteriosPorDefecto(PlantillaRubrica plantilla) {
        if (plantilla.getCriterio1Nombre() == null || plantilla.getCriterio1Nombre().isBlank()) {
            plantilla.setCriterio1Nombre("Criterio 1");
        }
        if (plantilla.getCriterio2Nombre() == null || plantilla.getCriterio2Nombre().isBlank()) {
            plantilla.setCriterio2Nombre("Criterio 2");
        }
        if (plantilla.getCriterio3Nombre() == null || plantilla.getCriterio3Nombre().isBlank()) {
            plantilla.setCriterio3Nombre("Criterio 3");
        }
        if (plantilla.getCriterio4Nombre() == null || plantilla.getCriterio4Nombre().isBlank()) {
            plantilla.setCriterio4Nombre("Criterio 4");
        }
    }

    private void enriquecerPlantillaConDocumentoPdf(PlantillaRubrica plantilla) {
        if (plantilla.getDocumentoId() == null || documentoRepo == null) {
            return;
        }
        Documento doc = documentoRepo.findById(plantilla.getDocumentoId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Documento PDF no encontrado con id: " + plantilla.getDocumentoId()));

        if (plantilla.getArchivoPdfNombre() == null || plantilla.getArchivoPdfNombre().isBlank()) {
            plantilla.setArchivoPdfNombre(doc.getNombreArchivo());
        }
        if (plantilla.getArchivoPdfUri() == null || plantilla.getArchivoPdfUri().isBlank()) {
            plantilla.setArchivoPdfUri(doc.getRutaUri());
        }
        if (plantilla.getTipoArchivoPdf() == null || plantilla.getTipoArchivoPdf().isBlank()) {
            plantilla.setTipoArchivoPdf(doc.getTipoArchivo());
        }
        if (plantilla.getTitulo() == null || plantilla.getTitulo().isBlank()) {
            plantilla.setTitulo(doc.getNombreArchivo());
        }
        plantilla.setOrigenRubrica("PDF");
    }

    private void enriquecerEvaluacionConDocumentoPdf(EvaluacionAlumno evaluacion) {
        if (evaluacion.getDocumentoId() == null || documentoRepo == null) {
            return;
        }
        Documento doc = documentoRepo.findById(evaluacion.getDocumentoId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Documento PDF no encontrado con id: " + evaluacion.getDocumentoId()));

        if (evaluacion.getArchivoPdfNombre() == null || evaluacion.getArchivoPdfNombre().isBlank()) {
            evaluacion.setArchivoPdfNombre(doc.getNombreArchivo());
        }
        if (evaluacion.getArchivoPdfUri() == null || evaluacion.getArchivoPdfUri().isBlank()) {
            evaluacion.setArchivoPdfUri(doc.getRutaUri());
        }
        if ((evaluacion.getTituloRubrica() == null || evaluacion.getTituloRubrica().isBlank())
                && (evaluacion.getTitulo() == null || evaluacion.getTitulo().isBlank())) {
            evaluacion.setTituloRubrica(doc.getNombreArchivo());
            evaluacion.setTitulo(doc.getNombreArchivo());
        }
        evaluacion.setOrigenRubrica("PDF");
    }

    private void vincularPlantillaYMetadatosPdf(EvaluacionAlumno evaluacion, PlantillaRubrica plantilla) {
        evaluacion.setPlantillaRubricaId(plantilla.getId());
        evaluacion.setTituloRubrica(plantilla.getTitulo());
        evaluacion.setTitulo(plantilla.getTitulo());

        if (evaluacion.getDocumentoId() == null && plantilla.getDocumentoId() != null) {
            evaluacion.setDocumentoId(plantilla.getDocumentoId());
        }
        if ((evaluacion.getArchivoPdfNombre() == null || evaluacion.getArchivoPdfNombre().isBlank())
                && plantilla.getArchivoPdfNombre() != null) {
            evaluacion.setArchivoPdfNombre(plantilla.getArchivoPdfNombre());
        }
        if ((evaluacion.getArchivoPdfUri() == null || evaluacion.getArchivoPdfUri().isBlank())
                && plantilla.getArchivoPdfUri() != null) {
            evaluacion.setArchivoPdfUri(plantilla.getArchivoPdfUri());
        }

        boolean esPdf = tieneDatosPdf(evaluacion.getDocumentoId(), evaluacion.getArchivoPdfNombre(), evaluacion.getArchivoPdfUri())
                || "PDF".equalsIgnoreCase(plantilla.getOrigenRubrica());
        if (evaluacion.getOrigenRubrica() == null || evaluacion.getOrigenRubrica().isBlank()) {
            evaluacion.setOrigenRubrica(esPdf ? "PDF" : "PLANTILLA");
        }
    }

    private String resolverTituloEvaluacion(EvaluacionAlumno evaluacion) {
        if (evaluacion.getTituloRubrica() != null && !evaluacion.getTituloRubrica().isBlank()) {
            return evaluacion.getTituloRubrica();
        }
        if (evaluacion.getTitulo() != null && !evaluacion.getTitulo().isBlank()) {
            return evaluacion.getTitulo();
        }
        return evaluacion.getArchivoPdfNombre();
    }

    private double obtenerPuntajeMaximoSeguro(PlantillaRubrica plantilla) {
        return (plantilla.getPuntajeMaximo() != null && plantilla.getPuntajeMaximo() > 0)
                ? plantilla.getPuntajeMaximo()
                : 20.0;
    }

    private void calcularYAplicarNotaYEstado(EvaluacionAlumno evaluacion,
                                             double puntajeMax,
                                             boolean usarNotaDirectaSiExiste,
                                             Double notaEntrante) {
        if (evaluacion.getPuntaje1() == null) evaluacion.setPuntaje1(0.0);
        if (evaluacion.getPuntaje2() == null) evaluacion.setPuntaje2(0.0);
        if (evaluacion.getPuntaje3() == null) evaluacion.setPuntaje3(0.0);
        if (evaluacion.getPuntaje4() == null) evaluacion.setPuntaje4(0.0);

        BigDecimal notaCalculada;
        if (usarNotaDirectaSiExiste && notaEntrante != null && notaEntrante >= 1.0) {
            notaCalculada = BigDecimal.valueOf(notaEntrante).setScale(2, RoundingMode.HALF_UP);
            double factor = Math.max(0.0, Math.min(1.0, (notaEntrante - 1.0) / 6.0));
            double porCriterio = BigDecimal.valueOf((puntajeMax * factor) / 4.0)
                    .setScale(2, RoundingMode.HALF_UP)
                    .doubleValue();
            evaluacion.setPuntaje1(porCriterio);
            evaluacion.setPuntaje2(porCriterio);
            evaluacion.setPuntaje3(porCriterio);
            evaluacion.setPuntaje4(porCriterio);
        } else {
            double puntajeObtenido = evaluacion.getPuntaje1()
                    + evaluacion.getPuntaje2()
                    + evaluacion.getPuntaje3()
                    + evaluacion.getPuntaje4();

            notaCalculada = BigDecimal.valueOf(1.0)
                    .add(BigDecimal.valueOf(puntajeObtenido)
                            .divide(BigDecimal.valueOf(puntajeMax), 10, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(6.0)))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        if (notaCalculada.compareTo(BigDecimal.valueOf(7.0)) > 0) {
            notaCalculada = BigDecimal.valueOf(7.00).setScale(2, RoundingMode.HALF_UP);
        } else if (notaCalculada.compareTo(BigDecimal.valueOf(1.0)) < 0) {
            notaCalculada = BigDecimal.valueOf(1.00).setScale(2, RoundingMode.HALF_UP);
        }

        evaluacion.setNotaFinal(notaCalculada.doubleValue());
        evaluacion.setNota(notaCalculada.doubleValue());
        evaluacion.setEstado(notaCalculada.compareTo(BigDecimal.valueOf(4.0)) >= 0 ? "APROBADO" : "REPROBADO");
    }

    private void aplicarFeedbackDocente(EvaluacionAlumno evaluacion, String feedback) {
        String resultado = feedback;
        if (resultado == null || resultado.isBlank()) {
            BigDecimal notaFormateada = BigDecimal.valueOf(evaluacion.getNotaFinal())
                    .setScale(2, RoundingMode.HALF_UP);
            resultado = "APROBADO".equals(evaluacion.getEstado())
                    ? "¡Buen trabajo! Nota: " + notaFormateada
                    : "Debe reforzar los contenidos. Nota: " + notaFormateada;
        }
        evaluacion.setFeedbackDocente(resultado);
        evaluacion.setFeedback(resultado);
    }

    private boolean tieneDatosPdf(Long documentoId, String archivoPdfNombre, String archivoPdfUri) {
        return (documentoId != null && documentoId > 0)
                || (archivoPdfNombre != null && !archivoPdfNombre.isBlank())
                || (archivoPdfUri != null && !archivoPdfUri.isBlank());
    }
}
