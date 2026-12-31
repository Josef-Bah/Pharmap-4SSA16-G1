package tn.esprit.pharmap.notification.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.pharmap.notification.dto.StockItemResponse;

import java.util.List;

@FeignClient(name = "stock-service")
public interface StockServiceClient {

    @GetMapping("/api/stocks/drugs/{drugId}")
    List<StockItemResponse> findByDrugId(@PathVariable("drugId") Long drugId);
}
