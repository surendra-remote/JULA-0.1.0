@Test
void process_whenOrderExists_returnsSuccessfulResponse() {
    String id = "ORDER-001";
    Order order = new Order(id);
    when(orderRepository.find(id)).thenReturn(order);

    OrderResponse result = target.process(id);

    assertNotNull(result);
    assertEquals(id, result.getId());
    assertTrue(result.isSuccess());
    verify(orderRepository).find(id);
}
