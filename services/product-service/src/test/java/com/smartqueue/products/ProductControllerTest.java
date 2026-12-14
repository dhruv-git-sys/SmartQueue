package com.smartqueue.products;
import static org.junit.jupiter.api.Assertions.*;import org.junit.jupiter.api.Test;import org.springframework.web.server.ResponseStatusException;
class ProductControllerTest {@Test void returnsSeededProducts(){var controller=new ProductController();assertEquals(3,controller.list().size());assertEquals("Wireless Headphones",controller.get("sku-100").get("name"));}@Test void unknownProductIsNotFound(){assertThrows(ResponseStatusException.class,()->new ProductController().get("missing"));}}
