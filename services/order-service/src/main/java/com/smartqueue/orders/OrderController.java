package com.smartqueue.orders;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/orders")
public class OrderController {
    private final Map<String,Map<String,Object>> data=new java.util.concurrent.ConcurrentHashMap<>();private final SimulationSettings simulation;
    public OrderController(SimulationSettings simulation){this.simulation=simulation;data.put("ord-1001",Map.of("id","ord-1001","status","PROCESSING","total",129.95,"currency","USD"));data.put("ord-1002",Map.of("id","ord-1002","status","SHIPPED","total",54.50,"currency","USD"));}

    @GetMapping public List<Map<String,Object>> list(){return List.copyOf(data.values());}
    @GetMapping("/{id}") public Map<String,Object> get(@PathVariable("id") String id){var v=data.get(id);if(v==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);return v;}
    @PostMapping public Map<String,Object> create(@RequestBody Map<String,Object> request){String id="ord-"+UUID.randomUUID().toString().substring(0,8);var order=new LinkedHashMap<String,Object>(request);order.put("id",id);order.putIfAbsent("status","CREATED");order.put("createdAt",Instant.now().toString());data.put(id,Map.copyOf(order));return order;}
}

