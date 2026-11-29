package cl.trazaport.clientes;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import cl.trazaport.common.Pagina;
import cl.trazaport.common.Rut;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** T-020: clientes. RUT validado con módulo 11 y guardado normalizado. Toda escritura se audita. */
@Service
@Transactional(noRollbackFor = ReglaNegocioException.class)
public class ClienteService {

    static final Set<String> TIPOS = Set.of("IMPORTADOR", "EXPORTADOR", "AGENTE_ADUANA", "AGENTE_CARGA");

    private final ClienteRepository repo;
    private final AuditoriaService auditoria;

    public ClienteService(ClienteRepository repo, AuditoriaService auditoria) {
        this.repo = repo;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public Pagina<ClienteDto> listar(String q, boolean soloActivos, Pageable pageable) {
        String patron = "%" + (q == null ? "" : q.trim().toLowerCase(Locale.ROOT)) + "%";
        return Pagina.de(repo.buscar(patron, soloActivos, pageable), ClienteDto::de);
    }

    @Transactional(readOnly = true)
    public ClienteDto obtener(UUID id) {
        return ClienteDto.de(buscar(id));
    }

    public ClienteDto crear(ClienteSolicitud s) {
        String rut = Rut.normalizar(s.rut());
        if (repo.existsByRut(rut)) {
            throw duplicado();
        }
        Cliente c = Cliente.nuevo();
        aplicar(c, s, rut);
        c.setActivo(true);
        c = repo.save(c);
        auditoria.registrar("CLIENTE_CREADO", "cliente", c.getId().toString(), null, snapshot(c));
        return ClienteDto.de(c);
    }

    public ClienteDto actualizar(UUID id, ClienteSolicitud s) {
        Cliente c = buscar(id);
        String rut = Rut.normalizar(s.rut());
        if (repo.existsByRutAndIdNot(rut, id)) {
            throw duplicado();
        }
        Map<String, Object> antes = snapshot(c);
        aplicar(c, s, rut);
        c = repo.save(c);
        auditoria.registrar("CLIENTE_ACTUALIZADO", "cliente", id.toString(), antes, snapshot(c));
        return ClienteDto.de(c);
    }

    public ClienteDto cambiarActivo(UUID id, boolean activo) {
        Cliente c = buscar(id);
        Map<String, Object> antes = snapshot(c);
        c.setActivo(activo);
        c = repo.save(c);
        auditoria.registrar(activo ? "CLIENTE_ACTIVADO" : "CLIENTE_DESACTIVADO", "cliente", id.toString(),
                antes, snapshot(c));
        return ClienteDto.de(c);
    }

    private void aplicar(Cliente c, ClienteSolicitud s, String rut) {
        String tipo = s.tipo().trim().toUpperCase(Locale.ROOT);
        if (!TIPOS.contains(tipo)) {
            throw new ReglaNegocioException("RN_CLIENTE_TIPO_INVALIDO",
                    "El tipo de cliente no es válido. Usa: " + String.join(", ", TIPOS.stream().sorted().toList()) + ".");
        }
        c.setRut(rut);
        c.setRazonSocial(s.razonSocial().trim());
        c.setTipo(tipo);
        String email = s.emailContacto() == null ? null : s.emailContacto().trim().toLowerCase(Locale.ROOT);
        c.setEmailContacto(email == null || email.isEmpty() ? null : email);
    }

    private Cliente buscar(UUID id) {
        return repo.findById(id).orElseThrow(() ->
                new ReglaNegocioException("CLIENTE_NO_ENCONTRADO", "El cliente no existe.", HttpStatus.NOT_FOUND));
    }

    private static ReglaNegocioException duplicado() {
        return new ReglaNegocioException("CLIENTE_RUT_DUPLICADO", "Ya existe un cliente con ese RUT.",
                HttpStatus.CONFLICT);
    }

    private static Map<String, Object> snapshot(Cliente c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rut", c.getRut());
        m.put("razonSocial", c.getRazonSocial());
        m.put("tipo", c.getTipo());
        m.put("emailContacto", c.getEmailContacto());
        m.put("activo", c.isActivo());
        return m;
    }
}
