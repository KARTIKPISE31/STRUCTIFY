package com.structify.service;

import com.structify.model.Appointment;
import com.structify.model.Builder;
import com.structify.model.User;
import com.structify.repository.AppointmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AppointmentService {

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private NotificationService notificationService;

    /**
     * Books a new consultation request (Status is PENDING by default).
     */
    @Transactional
    public Appointment bookAppointment(User user, Builder builder, LocalDate date, LocalTime time, String notes) {
        if (date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Cannot book a consultation date in the past.");
        }
        Appointment appointment = new Appointment(user, builder, date, time, "PENDING", notes);
        Appointment saved = appointmentRepository.save(appointment);

        // Notify builder user
        notificationService.sendNotification(
            builder.getUser(),
            "A new consultation has been booked by client " + user.getEmail() + " for " + date + " at " + time + ".",
            "APPOINTMENT"
        );

        return saved;
    }

    /**
     * Lists all appointments requested by a specific client (User).
     */
    public List<Appointment> getClientAppointments(UUID userId) {
        return appointmentRepository.findByUserIdOrderByAppointmentDateDesc(userId);
    }

    /**
     * Lists all appointments received by a specific builder.
     */
    public List<Appointment> getBuilderAppointments(UUID builderId) {
        return appointmentRepository.findByBuilderIdOrderByAppointmentDateDesc(builderId);
    }

    /**
     * Lists appointments for a builder filtered by a specific status.
     */
    public List<Appointment> getBuilderAppointmentsByStatus(UUID builderId, String status) {
        return appointmentRepository.findByBuilderIdAndStatusOrderByAppointmentDateDesc(builderId, status);
    }

    /**
     * Updates an appointment's status (Accept/Decline).
     */
    @Transactional
    public Appointment updateAppointmentStatus(UUID appointmentId, String status) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found with ID: " + appointmentId));
        
        String oldStatus = appointment.getStatus();
        if (!"PENDING".equals(oldStatus) && !"RESCHEDULED".equals(oldStatus)) {
            throw new IllegalStateException("Can only update status of pending or rescheduled appointments.");
        }
        
        appointment.setStatus(status);
        Appointment saved = appointmentRepository.save(appointment);

        // Notify appropriate party based on state transition
        if ("RESCHEDULED".equals(oldStatus) && "ACCEPTED".equals(status)) {
            // Client accepted builder's reschedule proposal -> Notify builder
            notificationService.sendNotification(
                appointment.getBuilder().getUser(),
                "Client " + appointment.getUser().getEmail() + " accepted the proposed rescheduled time for the consultation on " + appointment.getAppointmentDate() + ".",
                "APPOINTMENT"
            );
        } else if ("PENDING".equals(oldStatus) && ("ACCEPTED".equals(status) || "REJECTED".equals(status))) {
            // Builder accepted or rejected client's request -> Notify client
            notificationService.sendNotification(
                appointment.getUser(),
                "Your consultation request with " + appointment.getBuilder().getCompanyName() + " on " + appointment.getAppointmentDate() + " was " + status.toLowerCase() + ".",
                "APPOINTMENT"
            );
        }

        return saved;
    }

    /**
     * Reschedules an appointment (Builder proposes new Date/Time). Status shifts to RESCHEDULED.
     */
    @Transactional
    public Appointment rescheduleAppointment(UUID appointmentId, LocalDate newDate, LocalTime newTime) {
        if (newDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Rescheduled date cannot be in the past.");
        }
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found with ID: " + appointmentId));

        appointment.setAppointmentDate(newDate);
        appointment.setAppointmentTime(newTime);
        appointment.setStatus("RESCHEDULED"); // Show status as proposed reschedule
        Appointment saved = appointmentRepository.save(appointment);

        // Notify client user
        notificationService.sendNotification(
            appointment.getUser(),
            "Contractor " + appointment.getBuilder().getCompanyName() + " proposed to reschedule the consultation to " + newDate + " at " + newTime + ".",
            "APPOINTMENT"
        );

        return saved;
    }

    public Optional<Appointment> getAppointmentById(UUID id) {
        return appointmentRepository.findById(id);
    }
}
