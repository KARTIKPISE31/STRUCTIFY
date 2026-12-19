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

    @Autowired
    private EmailService emailService;

    @Transactional
    public Appointment bookAppointment(User user, Builder builder, LocalDate date, LocalTime time, String notes) {
        if (date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Cannot book a consultation date in the past.");
        }
        if (builder.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("You cannot book a consultation with your own company.");
        }
        if (appointmentRepository.existsConflictingSlot(builder.getId(), date, time)) {
            throw new IllegalArgumentException("This time slot is already booked for " + builder.getCompanyName() + ". Please pick a different date or time.");
        }

        Appointment appointment = new Appointment(user, builder, date, time, "PENDING", notes);
        Appointment saved = appointmentRepository.save(appointment);

        String msg = "A new consultation has been booked by " + user.getDisplayName() + " (" + user.getEmail() + ") for " + date + " at " + time + ".";
        notificationService.sendNotification(builder.getUser(), "New Consultation Request", msg, "APPOINTMENT");
        emailService.sendEmailAsync(builder.getUser().getEmail(), "Structify — New Consultation Request", msg);

        return saved;
    }

    public List<Appointment> getClientAppointments(UUID userId) {
        return appointmentRepository.findByUserIdOrderByAppointmentDateDesc(userId);
    }

    public List<Appointment> getBuilderAppointments(UUID builderId) {
        return appointmentRepository.findByBuilderIdOrderByAppointmentDateDesc(builderId);
    }

    public List<Appointment> getBuilderAppointmentsByStatus(UUID builderId, String status) {
        return appointmentRepository.findByBuilderIdAndStatusOrderByAppointmentDateDesc(builderId, status);
    }

    public boolean hasConfirmedConsultation(UUID userId, UUID builderId) {
        return appointmentRepository.existsByUserIdAndBuilderIdAndStatusIn(
                userId, builderId, List.of("ACCEPTED", "COMPLETED")
        );
    }

    @Transactional
    public Appointment updateAppointmentStatus(UUID appointmentId, String status) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found with ID: " + appointmentId));

        String oldStatus = appointment.getStatus();
        String newStatus = status != null ? status.toUpperCase() : "";

        boolean validTransition =
                (("PENDING".equals(oldStatus) || "RESCHEDULED".equals(oldStatus)) && ("ACCEPTED".equals(newStatus) || "REJECTED".equals(newStatus)))
                || ("ACCEPTED".equals(oldStatus) && "COMPLETED".equals(newStatus));

        if (!validTransition) {
            throw new IllegalStateException("Cannot change appointment status from " + oldStatus + " to " + newStatus + ".");
        }

        appointment.setStatus(newStatus);
        Appointment saved = appointmentRepository.save(appointment);

        if ("RESCHEDULED".equals(oldStatus) && "ACCEPTED".equals(newStatus)) {
            String msg = "Client " + appointment.getUser().getDisplayName() + " accepted the rescheduled consultation on " + appointment.getAppointmentDate() + " at " + appointment.getAppointmentTime() + ".";
            notificationService.sendNotification(appointment.getBuilder().getUser(), "Reschedule Accepted", msg, "APPOINTMENT");
            emailService.sendEmailAsync(appointment.getBuilder().getUser().getEmail(), "Structify — Reschedule Accepted", msg);
        } else if ("PENDING".equals(oldStatus) && ("ACCEPTED".equals(newStatus) || "REJECTED".equals(newStatus))) {
            String msg = "Your consultation request with " + appointment.getBuilder().getCompanyName() + " on " + appointment.getAppointmentDate() + " was " + newStatus.toLowerCase() + ".";
            notificationService.sendNotification(appointment.getUser(), "Consultation " + ("ACCEPTED".equals(newStatus) ? "Confirmed" : "Declined"), msg, "APPOINTMENT");
            emailService.sendEmailAsync(appointment.getUser().getEmail(), "Structify — Consultation Update", msg);
        } else if ("COMPLETED".equals(newStatus)) {
            String msg = "Your consultation with " + appointment.getBuilder().getCompanyName() + " on " + appointment.getAppointmentDate() + " is marked completed. You can now leave a review on their profile!";
            notificationService.sendNotification(appointment.getUser(), "Consultation Completed", msg, "APPOINTMENT");
            emailService.sendEmailAsync(appointment.getUser().getEmail(), "Structify — Consultation Completed", msg);
        }

        return saved;
    }

    @Transactional
    public Appointment cancelAppointmentByClient(UUID appointmentId, User client) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found with ID: " + appointmentId));

        if (!appointment.getUser().getId().equals(client.getId())) {
            throw new SecurityException("You can only cancel your own appointments.");
        }

        if (!List.of("PENDING", "ACCEPTED", "RESCHEDULED").contains(appointment.getStatus())) {
            throw new IllegalStateException("This appointment can no longer be cancelled.");
        }

        appointment.setStatus("CANCELLED");
        Appointment saved = appointmentRepository.save(appointment);

        String msg = "Client " + client.getDisplayName() + " cancelled the consultation scheduled for " + appointment.getAppointmentDate() + " at " + appointment.getAppointmentTime() + ".";
        notificationService.sendNotification(appointment.getBuilder().getUser(), "Consultation Cancelled", msg, "APPOINTMENT");
        emailService.sendEmailAsync(appointment.getBuilder().getUser().getEmail(), "Structify — Consultation Cancelled", msg);

        return saved;
    }

    @Transactional
    public Appointment rescheduleAppointment(UUID appointmentId, LocalDate newDate, LocalTime newTime) {
        if (newDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Rescheduled date cannot be in the past.");
        }
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found with ID: " + appointmentId));

        if (!List.of("PENDING", "RESCHEDULED", "ACCEPTED").contains(appointment.getStatus())) {
            throw new IllegalStateException("Cannot reschedule a " + appointment.getStatus().toLowerCase() + " appointment.");
        }

        if (appointmentRepository.existsConflictingSlotExcluding(appointment.getBuilder().getId(), newDate, newTime, appointmentId)) {
            throw new IllegalArgumentException("That rescheduled time slot is already taken.");
        }

        appointment.setAppointmentDate(newDate);
        appointment.setAppointmentTime(newTime);
        appointment.setStatus("RESCHEDULED");
        Appointment saved = appointmentRepository.save(appointment);

        String msg = "Contractor " + appointment.getBuilder().getCompanyName() + " proposed to reschedule your consultation to " + newDate + " at " + newTime + ".";
        notificationService.sendNotification(appointment.getUser(), "Reschedule Proposed", msg, "APPOINTMENT");
        emailService.sendEmailAsync(appointment.getUser().getEmail(), "Structify — Consultation Reschedule Proposed", msg);

        return saved;
    }

    public Optional<Appointment> getAppointmentById(UUID id) {
        return appointmentRepository.findById(id);
    }
}
