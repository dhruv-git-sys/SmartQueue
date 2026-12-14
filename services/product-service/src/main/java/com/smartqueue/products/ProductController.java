package com.smartqueue.products;
import java.util.*;import org.springframework.http.HttpStatus;import org.springframework.web.bind.annotation.*;import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/products") public class ProductController {
 private final Map<String,Map<String,Object>> data=Map.of("sku-100",Map.of("id","sku-100","name","Wireless Headphones","price",89.99,"stock",42),"sku-200",Map.of("id","sku-200","name","Mechanical Keyboard","price",129.00,"stock",18),"sku-300",Map.of("id","sku-300","name","USB-C Dock","price",74.50,"stock",67));
 @GetMapping public List<Map<String,Object>> list(){return List.copyOf(data.values());}
 @GetMapping("/{id}") public Map<String,Object> get(@PathVariable("id") String id){var item=data.get(id);if(item==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);return item;}
}
