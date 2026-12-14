package com.smartqueue.orders;
import static org.junit.jupiter.api.Assertions.*;import org.junit.jupiter.api.Test;import org.springframework.web.server.ResponseStatusException;
class OrderControllerTest {@Test void createsAndReadsOrders(){var controller=new OrderController(new SimulationSettings());var order=controller.create(java.util.Map.of("item","SKU-1","total",12));assertNotNull(controller.get(order.get("id").toString()));assertEquals(3,controller.list().size());}@Test void unknownOrderIsNotFound(){assertThrows(ResponseStatusException.class,()->new OrderController(new SimulationSettings()).get("missing"));}}

