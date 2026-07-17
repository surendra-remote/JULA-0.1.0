package example.order;

public class OrderService {
    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public OrderResponse process(String id) {
        OrderResponse response = new OrderResponse();
        response.setId(id);
        Order order = orderRepository.find(id);
        if (order == null) {
            response.setSuccess(false);
            return response;
        }
        response.setSuccess(true);
        return response;
    }
}
