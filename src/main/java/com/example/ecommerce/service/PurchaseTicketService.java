package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.order.ResubmitTicketRequest;
import com.example.ecommerce.dto.request.order.TicketDecisionRequest;
import com.example.ecommerce.dto.response.PurchaseTicketResponse;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface PurchaseTicketService {

    List<PurchaseTicketResponse> createTicketsForOrder(Order order, User currentUser, String userNote);

    Page<PurchaseTicketResponse> getTicketsForPO(TicketStatus status, Pageable pageable, String poUsername);

    PurchaseTicketResponse getTicketById(Long ticketId, String currentUsername);

    PurchaseTicketResponse approveTicket(Long ticketId, TicketDecisionRequest request, String poUsername);

    PurchaseTicketResponse rejectTicket(Long ticketId, TicketDecisionRequest request, String poUsername);

    PurchaseTicketResponse returnTicket(Long ticketId, TicketDecisionRequest request, String poUsername);

    PurchaseTicketResponse resubmitTicket(Long ticketId, ResubmitTicketRequest request, String userUsername);

    List<PurchaseTicketResponse> getTicketsByOrderId(Long orderId, String currentUsername);
}
