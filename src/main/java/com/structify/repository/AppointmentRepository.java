package com.structify.repository;

import com.structify.model.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {
    List<Appointment> findByUserIdOrderByAppointmentDateDesc(UUID userId);
    List<Appointment> findByBuilderIdOrderByAppointmentDateDesc(UUID builderId);
    List<Appointment> findByBuilderIdAndStatusOrderByAppointmentDateDesc(UUID builderId, String status);

    @Query("SELECT COUNT(a) > 0 FROM Appointment a WHERE a.builder.id = :builderId AND a.appointmentDate = :date AND a.appointmentTime = :time AND a.status IN ('PENDING', 'ACCEPTED', 'RESCHEDULED')")
    boolean existsConflictingSlot(@Param("builderId") UUID builderId, @Param("date") LocalDate date, @Param("time") LocalTime time);

    @Query("SELECT COUNT(a) > 0 FROM Appointment a WHERE a.builder.id = :builderId AND a.appointmentDate = :date AND a.appointmentTime = :time AND a.id <> :excludeId AND a.status IN ('PENDING', 'ACCEPTED', 'RESCHEDULED')")
    boolean existsConflictingSlotExcluding(@Param("builderId") UUID builderId, @Param("date") LocalDate date, @Param("time") LocalTime time, @Param("excludeId") UUID excludeId);

    boolean existsByUserIdAndBuilderIdAndStatusIn(UUID userId, UUID builderId, Collection<String> statuses);
}
