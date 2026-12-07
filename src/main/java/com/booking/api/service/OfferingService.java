package com.booking.api.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.booking.api.common.ServiceRequest;
import com.booking.api.common.ServiceResponse;
import com.booking.api.handler.ForbiddenException;
import com.booking.api.handler.NotFoundException;
import com.booking.api.repository.ServiceOfferingRepository;
import com.booking.api.repository.UserRepository;
import com.booking.api.user.User;

@Service 
public class OfferingService {
    private final ServiceOfferingRepository serviceOfferingRepository;
    private final UserRepository userRepository;

    public OfferingService(ServiceOfferingRepository serviceOfferingRepository, UserRepository userRepository) {
        this.serviceOfferingRepository = serviceOfferingRepository;
        this.userRepository = userRepository;
    }

    @Transactional (readOnly = true)
    public List<ServiceResponse> listActiveForProvider(Long providerId) {
        return serviceOfferingRepository.findByProviderIdAndActiveTrueOrderByName(providerId).stream()
                .map(ServiceResponse::from)
                .toList();
    }

    @Transactional 
    public ServiceResponse create(Long providerId, ServiceRequest request) {
        User provider = userRepository.findById(providerId)
            .orElseThrow(() -> NotFoundException.of("User", providerId));
        ServiceOffering serviceOffering = new ServiceOffering(provider, request.name().trim(), request.description(), request.durationMinutes(), request.price());
        serviceOfferingRepository.save(serviceOffering);
        return ServiceResponse.from(serviceOffering);
    }

    @Transactional 
    public ServiceResponse update(Long serviceId, Long actorId, ServiceRequest request) {
        ServiceOffering offering = loadOwned(serviceId, actorId);
        offering.update(request.name().trim(), request.description(), request.durationMinutes(), request.price());
        return ServiceResponse.from(offering);
    }

    @Transactional 
    public void deactivate(Long serviceId, Long actorId) {
        loadOwned(serviceId, actorId).deactivate();
    }

    private ServiceOffering loadOwned(Long serviceId, Long actorId) {
        ServiceOffering offering = serviceOfferingRepository.findWithProviderById(serviceId)
            .orElseThrow(() -> NotFoundException.of("Service", serviceId));
        if (!offering.getProvider().getId().equals(actorId))
            throw new ForbiddenException("You can only change your own services");
        return offering;
    }
}
