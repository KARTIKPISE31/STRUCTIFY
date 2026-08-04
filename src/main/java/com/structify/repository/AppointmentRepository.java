package com.structify.repository;

import com.structify.model.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {
    List<Appointment> findByUserIdOrderByAppointmentDateDesc(UUID userId);
    List<Appointment> findByBuilderIdOrderByAppointmentDateDesc(UUID builderId);
    List<Appointment> findByBuilderIdAndStatusOrderByAppointmentDateDesc(UUID builderId, String status);
}
