package cl.esfocar.backend_esfocar.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "plantillas_rubrica")
@JsonIgnoreProperties(ignoreUnknown = true)
public class PlantillaRubrica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titulo;

    // "Individual" o "Grupal"
    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false)
    private String criterio1Nombre;

    @Column(nullable = false)
    private String criterio2Nombre;

    @Column(nullable = false)
    private String criterio3Nombre;

    @Column(nullable = false)
    private String criterio4Nombre;

    // Puntaje máximo posible (suma de los 4 criterios)
    @Column(nullable = false)
    private Double puntajeMaximo;

    // Origen de la rúbrica: "PLANTILLA" (creada en el sistema) o "PDF" (basada en archivo PDF)
    @Column(length = 30)
    private String origenRubrica;

    // Referencia opcional al documento PDF en tabla documentos
    private Long documentoId;

    @JsonAlias({"pdfNombre", "nombrePdf", "nombreArchivo", "archivoPdfNombre"})
    private String archivoPdfNombre;

    @JsonAlias({"pdfUri", "rutaUri", "uriPdf", "archivoPdfUri"})
    @Column(length = 1000)
    private String archivoPdfUri;

    @JsonAlias({"tipoArchivo", "tipoArchivoPdf"})
    private String tipoArchivoPdf;

    @Column(nullable = false)
    private LocalDateTime fechaCreacion;

    @PrePersist
    public void prePersist() {
        if (this.fechaCreacion == null) {
            this.fechaCreacion = LocalDateTime.now();
        }
        completarValoresPorDefecto();
    }

    @PreUpdate
    public void preUpdate() {
        completarValoresPorDefecto();
    }

    private void completarValoresPorDefecto() {
        boolean tienePdf = this.documentoId != null
                || (this.archivoPdfNombre != null && !this.archivoPdfNombre.isBlank())
                || (this.archivoPdfUri != null && !this.archivoPdfUri.isBlank());

        if (this.origenRubrica == null || this.origenRubrica.isBlank()) {
            this.origenRubrica = tienePdf ? "PDF" : "PLANTILLA";
        }
        if (tienePdf && (this.tipoArchivoPdf == null || this.tipoArchivoPdf.isBlank())) {
            this.tipoArchivoPdf = "PDF";
        }
        if (this.titulo == null || this.titulo.isBlank()) {
            this.titulo = (this.archivoPdfNombre != null && !this.archivoPdfNombre.isBlank())
                    ? this.archivoPdfNombre.trim()
                    : "Rúbrica de Evaluación";
        }
        if (this.tipo == null || this.tipo.isBlank()) {
            this.tipo = "Individual";
        }
        if (this.criterio1Nombre == null || this.criterio1Nombre.isBlank()) {
            this.criterio1Nombre = "Criterio 1";
        }
        if (this.criterio2Nombre == null || this.criterio2Nombre.isBlank()) {
            this.criterio2Nombre = "Criterio 2";
        }
        if (this.criterio3Nombre == null || this.criterio3Nombre.isBlank()) {
            this.criterio3Nombre = "Criterio 3";
        }
        if (this.criterio4Nombre == null || this.criterio4Nombre.isBlank()) {
            this.criterio4Nombre = "Criterio 4";
        }
        if (this.puntajeMaximo == null || this.puntajeMaximo <= 0) {
            this.puntajeMaximo = 20.0;
        }
    }
}
