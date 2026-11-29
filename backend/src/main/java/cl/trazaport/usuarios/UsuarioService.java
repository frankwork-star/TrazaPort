package cl.trazaport.usuarios;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import cl.trazaport.auth.RefreshTokenService;
import cl.trazaport.common.Pagina;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** T-010 y T-015: usuarios, roles y RN-23. Toda escritura se audita (sin contraseñas). */
@Service
@Transactional(noRollbackFor = ReglaNegocioException.class)
public class UsuarioService {

    private static final String ADMIN = "ADMIN";
    private static final String CLIENTE = "CLIENTE";

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder encoder;
    private final RefreshTokenService refreshTokens;
    private final AuditoriaService auditoria;

    public UsuarioService(UsuarioRepository usuarios, RolRepository roles, PasswordEncoder encoder,
            RefreshTokenService refreshTokens, AuditoriaService auditoria) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.encoder = encoder;
        this.refreshTokens = refreshTokens;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public Pagina<UsuarioDto> listar(Pageable pageable) {
        return Pagina.de(usuarios.findAll(pageable), UsuarioDto::de);
    }

    @Transactional(readOnly = true)
    public UsuarioDto obtener(UUID id) {
        return UsuarioDto.de(buscar(id));
    }

    public UsuarioDto crear(UsuarioCrear s) {
        String email = s.email().trim().toLowerCase(Locale.ROOT);
        if (usuarios.existsByEmail(email)) {
            throw new ReglaNegocioException("USUARIO_EMAIL_DUPLICADO", "Ya existe un usuario con ese correo.",
                    HttpStatus.CONFLICT);
        }
        validarPassword(s.password());
        Rol rol = rolValido(s.rol());
        validarClienteSegunRol(rol, s.clienteId());

        Usuario u = new Usuario();
        u.setEmail(email);
        u.setNombreCompleto(s.nombreCompleto().trim());
        u.setRol(rol);
        u.setClienteId(s.clienteId());
        u.setPasswordHash(encoder.encode(s.password()));
        u.setActivo(true);
        u = usuarios.save(u);

        auditoria.registrar("USUARIO_CREADO", "usuario", u.getId().toString(), null, snapshot(u));
        return UsuarioDto.de(u);
    }

    public UsuarioDto actualizar(UUID id, UsuarioActualizar s, UUID actorId) {
        Usuario u = buscar(id);
        Map<String, Object> antes = snapshot(u);
        Rol rol = rolValido(s.rol());
        validarClienteSegunRol(rol, s.clienteId());
        if (id.equals(actorId) && !ADMIN.equals(rol.getCodigo())) {
            throw invalido("El administrador no puede quitarse a sí mismo el rol de administrador.");
        }
        u.setNombreCompleto(s.nombreCompleto().trim());
        u.setRol(rol);
        u.setClienteId(s.clienteId());
        usuarios.save(u);

        auditoria.registrar("USUARIO_ACTUALIZADO", "usuario", id.toString(), antes, snapshot(u));
        return UsuarioDto.de(u);
    }

    public UsuarioDto cambiarActivo(UUID id, boolean activo, UUID actorId) {
        if (id.equals(actorId) && !activo) {
            throw invalido("El administrador no puede desactivarse a sí mismo.");
        }
        Usuario u = buscar(id);
        Map<String, Object> antes = snapshot(u);
        u.setActivo(activo);
        usuarios.save(u);
        if (!activo) {
            refreshTokens.revocarTodos(id); // cierra sus sesiones de refresh
        }
        auditoria.registrar(activo ? "USUARIO_ACTIVADO" : "USUARIO_DESACTIVADO", "usuario", id.toString(),
                antes, snapshot(u));
        return UsuarioDto.de(u);
    }

    public void restablecerPassword(UUID id, String nuevaPassword) {
        validarPassword(nuevaPassword);
        Usuario u = buscar(id);
        u.setPasswordHash(encoder.encode(nuevaPassword));
        u.setIntentosFallidos((short) 0);
        u.setBloqueadoHasta(null);
        usuarios.save(u);
        refreshTokens.revocarTodos(id);
        auditoria.registrar("PASSWORD_RESTABLECIDA", "usuario", id.toString(), null, null);
    }

    /** Primer arranque: crea el administrador si todavía no existe ninguno. Devuelve true si lo creó. */
    public boolean crearAdministradorInicial(String email, String password) {
        if (usuarios.existsByRol_Codigo(ADMIN)) {
            return false;
        }
        String correo = email.trim().toLowerCase(Locale.ROOT);
        validarPassword(password);
        Usuario u = new Usuario();
        u.setEmail(correo);
        u.setNombreCompleto("Administrador");
        u.setRol(rolValido(ADMIN));
        u.setPasswordHash(encoder.encode(password));
        u.setActivo(true);
        u = usuarios.save(u);
        auditoria.registrar(null, "ADMIN_INICIAL_CREADO", "usuario", u.getId().toString(), null, snapshot(u));
        return true;
    }

    // ---------- reglas auxiliares ----------

    private Usuario buscar(UUID id) {
        return usuarios.findById(id).orElseThrow(() ->
                new ReglaNegocioException("USUARIO_NO_ENCONTRADO", "El usuario no existe.", HttpStatus.NOT_FOUND));
    }

    private Rol rolValido(String codigo) {
        return roles.findByCodigo(codigo == null ? "" : codigo.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> invalido("El rol indicado no existe."));
    }

    /** RN-23: un usuario CLIENTE exige cliente_id; los demás roles no deben tenerlo. */
    private void validarClienteSegunRol(Rol rol, UUID clienteId) {
        boolean esCliente = CLIENTE.equals(rol.getCodigo());
        if (esCliente && clienteId == null) {
            throw invalido("Un usuario con rol CLIENTE debe estar asociado a un cliente.");
        }
        if (!esCliente && clienteId != null) {
            throw invalido("Solo los usuarios con rol CLIENTE pueden asociarse a un cliente.");
        }
    }

    private void validarPassword(String password) {
        boolean ok = password != null && password.length() >= 12 && password.length() <= 64
                && password.chars().anyMatch(Character::isLetter)
                && password.chars().anyMatch(Character::isDigit);
        if (!ok) {
            throw new ReglaNegocioException("PASSWORD_DEBIL",
                    "La contraseña debe tener entre 12 y 64 caracteres, con letras y números.",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }
    }

    private static ReglaNegocioException invalido(String detalle) {
        return new ReglaNegocioException("RN_USUARIO_INVALIDO", detalle);
    }

    /** Datos para auditoría: jamás incluye contraseñas ni hashes. */
    private static Map<String, Object> snapshot(Usuario u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("email", u.getEmail());
        m.put("nombreCompleto", u.getNombreCompleto());
        m.put("rol", u.getRol().getCodigo());
        m.put("clienteId", u.getClienteId() == null ? null : u.getClienteId().toString());
        m.put("activo", u.isActivo());
        return m;
    }
}
