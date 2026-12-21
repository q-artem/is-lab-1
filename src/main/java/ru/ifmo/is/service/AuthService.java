package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.ifmo.is.model.AppUser;
import ru.ifmo.is.model.Role;
import ru.ifmo.is.repository.UserRepository;

@ApplicationScoped
public class AuthService {

    @Inject
    private UserRepository users;

    @Inject
    private TxBoundary tx;

    public AppUser login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Введите логин и пароль");
        }
        AppUser user = users.findByUsername(username.trim());
        if (user == null || !user.getPasswordHash().equals(PasswordUtil.hash(password))) {
            throw new IllegalArgumentException("Неверный логин или пароль");
        }
        return user;
    }

    public AppUser register(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Логин не может быть пустым");
        }
        if (password == null || password.length() < 3) {
            throw new IllegalArgumentException("Пароль должен содержать не менее 3 символов");
        }
        String normalized = username.trim();
        return tx.inNewTx(() -> {
            if (users.findByUsername(normalized) != null) {
                throw new IllegalArgumentException("Пользователь с логином '" + normalized + "' уже существует");
            }
            AppUser user = new AppUser();
            user.setUsername(normalized);
            user.setPasswordHash(PasswordUtil.hash(password));
            user.setRole(Role.USER);
            users.persist(user);
            return user;
        });
    }
}
