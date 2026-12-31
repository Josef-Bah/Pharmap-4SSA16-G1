package tn.esprit.pharmap.reservation.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "stock-service")
public interface StockClient {
	@PostMapping("/api/stocks/hold")
	Object hold(@RequestBody HoldRequest request);

	@PostMapping("/api/stocks/release")
	Object release(@RequestBody ReleaseRequest request);

	@PostMapping("/api/stocks/confirm")
	Object confirm(@RequestBody ConfirmRequest request);

	record ConfirmRequest(Long reservationId) {}

	record HoldRequest(Long pharmacyId, Long drugId, Integer quantity, Long reservationId) {}
	record ReleaseRequest(Long pharmacyId, Long drugId, Integer quantity, Long reservationId) {}
}
