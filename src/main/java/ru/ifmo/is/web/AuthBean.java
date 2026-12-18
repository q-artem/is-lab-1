package ru.ifmo.is.web;

import jakarta.enterprise.context.SessionScoped;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpSession;
import lombok.Getter;
import lombok.Setter;
import ru.ifmo.is.model.AppUser;
import ru.ifmo.is.model.Role;
import ru.ifmo.is.service.AuthService;

import java.io.Serializable;

@Named
@SessionScoped
public class AuthBean implements Serializable {

    public static final String SESSION_USER_KEY = "AUTH_USER";

    @Inject
    private AuthService authService;

    @Getter
    private AppUser currentUser;

    @Getter
    @Setter
    private String username;

    @Getter
    @Setter
    private String password;

    @Getter
    @Setter
    private String regUsername;

    @Getter
    @Setter
    private String regPassword;

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public boolean isAdmin() {
        return currentUser != null && currentUser.getRole() == Role.ADMIN;
    }

    public String login() {
        try {
            currentUser = authService.login(username, password);
            password = null;
            storeInSession(currentUser);
            return "/index.xhtml?faces-redirect=true";
        } catch (Exception e) {
            Messages.error(e);
            return null;
        }
    }

    public String register() {
        try {
            currentUser = authService.register(regUsername, regPassword);
            regPassword = null;
            storeInSession(currentUser);
            return "/index.xhtml?faces-redirect=true";
        } catch (Exception e) {
            Messages.error(e);
            return null;
        }
    }

    public String logout() {
        currentUser = null;
        FacesContext ctx = FacesContext.getCurrentInstance();
        if (ctx != null) {
            ctx.getExternalContext().invalidateSession();
        }
        return "/login.xhtml?faces-redirect=true";
    }

    private void storeInSession(AppUser user) {
        FacesContext ctx = FacesContext.getCurrentInstance();
        if (ctx != null) {
            HttpSession session = (HttpSession) ctx.getExternalContext().getSession(true);
            session.setAttribute(SESSION_USER_KEY, user);
        }
    }
}
