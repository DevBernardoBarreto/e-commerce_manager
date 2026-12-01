package br.uniceub.ecommerce.inventory.web;

import br.uniceub.ecommerce.inventory.service.InventoryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** API REST de estoque. Exposta via gateway em /api/inventory. */
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<StockResponse> list() {
        return service.list().stream().map(StockResponse::from).toList();
    }

    /** Alerta de estoque baixo: itens com quantidade <= minimo configurado. */
    @GetMapping("/low-stock")
    public List<StockResponse> lowStock() {
        return service.lowStock().stream().map(StockResponse::from).toList();
    }

    @GetMapping("/{productId}")
    public StockResponse get(@PathVariable Long productId) {
        return StockResponse.from(service.get(productId));
    }

    @GetMapping("/{productId}/movements")
    public List<MovementResponse> history(@PathVariable Long productId) {
        return service.history(productId).stream().map(MovementResponse::from).toList();
    }

    @PostMapping("/{productId}/entries")
    public StockResponse entry(@PathVariable Long productId, @Valid @RequestBody MovementRequest req) {
        return StockResponse.from(service.registerEntry(productId, req.quantity(), req.reason(), req.sku()));
    }

    @PostMapping("/{productId}/exits")
    public StockResponse exit(@PathVariable Long productId, @Valid @RequestBody MovementRequest req) {
        return StockResponse.from(service.registerExit(productId, req.quantity(), req.reason()));
    }

    @PutMapping("/{productId}/min-quantity")
    public StockResponse minQuantity(@PathVariable Long productId, @Valid @RequestBody MinQuantityRequest req) {
        return StockResponse.from(service.updateMinQuantity(productId, req.minQuantity()));
    }

    /** Usado pelo Order Service: baixa atomica de todos os itens do pedido. */
    @PostMapping("/reservations")
    public ResponseEntity<Void> reserve(@Valid @RequestBody ReservationRequest req) {
        service.reserve(req.orderId(), req.items());
        return ResponseEntity.noContent().build();
    }

    /** Usado pelo Order Service na compensacao/cancelamento: devolve o estoque reservado. */
    @PostMapping("/reservations/{orderId}/release")
    public ResponseEntity<Void> release(@PathVariable Long orderId) {
        service.release(orderId);
        return ResponseEntity.noContent().build();
    }
}
