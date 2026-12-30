package it.cinecore.palinsesto.controller;

import it.cinecore.palinsesto.dto.MappaPostiResponse;
import it.cinecore.palinsesto.dto.SpettacoloRiepilogo;
import it.cinecore.palinsesto.entity.Sala;
import it.cinecore.palinsesto.entity.StatoSpettacolo;
import it.cinecore.palinsesto.service.BloccoPostiService;
import it.cinecore.palinsesto.service.SalaService;
import it.cinecore.palinsesto.service.SpettacoloService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/palinsesto")
public class PalinsestoPubblicoController {

    private static final Set<String> RUOLI_VALIDI = Set.of("SPETTATORE", "ORGANIZZATORE", "STAFF");

    private final SpettacoloService spettacoloService;
    private final BloccoPostiService bloccoPostiService;
    private final SalaService salaService;

    public PalinsestoPubblicoController(
            SpettacoloService spettacoloService,
            BloccoPostiService bloccoPostiService,
            SalaService salaService
    ) {
        this.spettacoloService = spettacoloService;
        this.bloccoPostiService = bloccoPostiService;
        this.salaService = salaService;
    }

    public record SalaResponse(UUID salaId, String nome, int capienza) {}

    public record CreaSalaRequest(
            @NotBlank @Size(max = 100) String nome,
            @Min(1) @Max(26) int numeroFile,
            @Min(1) @Max(100) int postiPerFila
    ) {}

    public record CreaSpettacoloRequest(
            @NotNull UUID salaId,
            @NotBlank @Size(max = 200) String titolo,
            @NotNull Instant inizio,
            @NotNull Instant fine,
            @Min(0) int prezzoBaseCentesimi
    ) {}

    @GetMapping("/spettacoli")
    public List<SpettacoloRiepilogo> getCatalogo(
            @RequestParam(required = false) Instant dal,
            @RequestParam(required = false) Instant al,
            @RequestParam(required = false) StatoSpettacolo stato,
            @RequestParam(required = false) UUID salaId
    ) {
        return spettacoloService.trovaCatalogo(dal, al, stato, salaId);
    }

    @GetMapping("/spettacoli/{spettacoloId}")
    public SpettacoloRiepilogo getSpettacolo(@PathVariable UUID spettacoloId) {
        return SpettacoloRiepilogo.from(spettacoloService.getById(spettacoloId));
    }

    @GetMapping("/spettacoli/{spettacoloId}/posti")
    public MappaPostiResponse getPosti(@PathVariable UUID spettacoloId) {
        return bloccoPostiService.getPostiSpettacolo(spettacoloId);
    }

    @GetMapping("/sale")
    public List<SalaResponse> getSale() {
        return salaService.trovaTutte().stream()
                .map(s -> new SalaResponse(s.id(), s.nome(), s.capienza()))
                .toList();
    }

    @PostMapping("/sale")
    public ResponseEntity<SalaResponse> creaSala(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @Valid @RequestBody CreaSalaRequest request
    ) {
        verificaStaff(userId, role);
        Sala sala = salaService.creaSala(request.nome(), request.numeroFile(), request.postiPerFila());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new SalaResponse(sala.getId(), sala.getNome(), sala.getCapienza()));
    }

    @PostMapping("/spettacoli")
    public ResponseEntity<SpettacoloRiepilogo> creaSpettacolo(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @Valid @RequestBody CreaSpettacoloRequest request
    ) {
        verificaStaff(userId, role);
        SpettacoloRiepilogo res = spettacoloService.creaSpettacolo(
                request.salaId(), request.titolo(), request.inizio(), request.fine(), request.prezzoBaseCentesimi()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(res);
    }

    @PutMapping("/spettacoli/{spettacoloId}/cancella")
    public SpettacoloRiepilogo cancellaSpettacolo(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable UUID spettacoloId
    ) {
        verificaStaff(userId, role);
        return spettacoloService.cancellaSpettacolo(spettacoloId);
    }

    private void verificaStaff(String userId, String role) {
        if (userId == null || userId.isBlank() || role == null || role.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Header X-User-Id e X-User-Role obbligatori");
        }
        try {
            UUID.fromString(userId.trim());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "X-User-Id deve essere un UUID valido");
        }
        String r = role.trim();
        if (!RUOLI_VALIDI.contains(r)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "X-User-Role non valido");
        }
        if (!"STAFF".equals(r)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Operazione riservata a STAFF");
        }
    }
}
