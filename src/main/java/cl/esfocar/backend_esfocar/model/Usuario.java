package cl.esfocar.backend_esfocar.model;

import cl.esfocar.backend_esfocar.util.RutUtils;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "usuarios",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_usuarios_rut", columnNames = "rut"),
                @UniqueConstraint(name = "uk_usuarios_correo", columnNames = "correo")
        },
        indexes = {
                @Index(name = "idx_usuarios_rut", columnList = "rut", unique = true),
                @Index(name = "idx_usuarios_correo", columnList = "correo", unique = true)
        }
)
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String apellido;

    // RUT único normalizado (12345678-K) cuando no es nulo (obligatorio para Estudiante)
    @Column(unique = true)
    private String rut;

    @Column(nullable = false)
    private String fechaNacimiento;

    @Column(nullable = false, unique = true)
    private String correo;

    @Column(nullable = false)
    private String contrasena;

    // "Admin", "Docente" o "Estudiante"
    @Column(nullable = false)
    private String rol = "Docente";

    // false por defecto; Admin lo cambia a true
    @Column(nullable = false)
    private Boolean cuentaActiva = false;

    public void setRut(String rut) {
        if (rut == null || rut.isBlank()) {
            this.rut = null;
        } else {
            this.rut = RutUtils.normalizarRut(rut);
        }
    }

    public void setCorreo(String correo) {
        this.correo = (correo == null) ? null : correo.trim().toLowerCase();
    }

    @PrePersist
    public void prePersist() {
        normalizarCampos();
    }

    @PreUpdate
    public void preUpdate() {
        normalizarCampos();
    }

    private void normalizarCampos() {
        if (this.rut != null) {
            if (this.rut.isBlank()) {
                this.rut = null;
            } else {
                this.rut = RutUtils.normalizarRut(this.rut);
            }
        }
        if (this.correo != null) {
            this.correo = this.correo.trim().toLowerCase();
        }
        if (this.nombre != null) {
            this.nombre = this.nombre.trim();
        }
        if (this.apellido != null) {
            this.apellido = this.apellido.trim();
        }
        if (this.fechaNacimiento != null) {
            this.fechaNacimiento = this.fechaNacimiento.trim();
        }
        if (this.rol == null || this.rol.isBlank()) {
            this.rol = "Docente";
        }
        if (this.cuentaActiva == null) {
            this.cuentaActiva = false;
        }
    }
}
