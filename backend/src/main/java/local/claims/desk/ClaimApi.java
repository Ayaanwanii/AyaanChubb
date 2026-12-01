package local.claims.desk;

import java.util.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class ClaimApi {
    private final ClaimService service;
    ClaimApi(ClaimService service) { this.service=service; }
    static boolean staff(Authentication a) {
        return a.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals("ROLE_STAFF"));
    }
    static void claimant(Authentication a) {
        if (staff(a)) throw ClaimService.error(HttpStatus.FORBIDDEN,"A claimant account is required.");
    }
    @GetMapping("/markets") Map<String,String> markets() { return new TreeMap<>(ClaimService.MARKETS); }
    @PostMapping("/claims") @ResponseStatus(HttpStatus.CREATED)
    ClaimService.Detail submit(Authentication a,@Valid @RequestBody ClaimService.Intake input) {
        claimant(a); return service.submit(a.getName(),input);
    }
    @GetMapping("/claims/mine") List<ClaimService.Summary> mine(Authentication a) {
        claimant(a); return service.mine(a.getName());
    }
    @GetMapping("/claims/{id}") ClaimService.Detail read(Authentication a,@PathVariable UUID id) {
        return service.read(id,a.getName(),staff(a));
    }
}

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> status(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("code",e.getStatusCode().value(),"message",e.getReason()));
    }
    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    ResponseEntity<?> invalid(org.springframework.web.bind.MethodArgumentNotValidException e) {
        var fields=new TreeMap<String,String>();
        e.getBindingResult().getFieldErrors().forEach(f->fields.put(f.getField(),f.getDefaultMessage()));
        return ResponseEntity.badRequest().body(Map.of("code",400,"message","Check the highlighted fields.","fields",fields));
    }
}
