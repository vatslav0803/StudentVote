package ua.polissia.studentvote.service;

/** Надсилання листів. У прототипі — запис у журнал; для експлуатації — реалізація через SMTP університету. */
public interface MailService {
    void send(String to, String subject, String body);
}
