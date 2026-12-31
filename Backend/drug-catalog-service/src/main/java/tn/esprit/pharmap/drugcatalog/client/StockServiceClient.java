package tn.esprit.pharmap.drugcatalog.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.pharmap.drugcatalog.dto.StockItemResponse;

import java.util.List;

@FeignClient(name = "stock-service")
public interface StockServiceClient {

    @GetMapping("/api/stocks/drugs/{drugId}")
    List<StockItemResponse> findByDrugId(@PathVariable("drugId") Long drugId);

    @GetMapping("/api/stocks/drugs")
    List<StockItemResponse> findByDrugIds(@RequestParam("drugIds") List<Long> drugIds);
}
