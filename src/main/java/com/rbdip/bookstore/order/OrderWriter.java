package com.rbdip.bookstore.order;

import java.util.List;
import org.springframework.stereotype.Component;

@Component
class OrderWriter {

    private static final String INITIAL_STATUS = "new";

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;

    OrderWriter(CustomerRepository customerRepository, OrderRepository orderRepository) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
    }

    Order save(CreateOrderRequest request, List<OrderLine> lines) {
        Customer customer = customerRepository.findOrCreate(
                request.customerFullName(), request.customerAddress(), request.customerPhone());
        Order order = new Order(customer, INITIAL_STATUS);
        for (OrderLine line : lines) {
            order.addItem(line.product(), line.quantity());
        }
        return orderRepository.save(order);
    }
}
