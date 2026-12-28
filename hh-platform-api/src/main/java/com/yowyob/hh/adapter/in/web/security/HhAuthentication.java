package com.yowyob.hh.adapter.in.web.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import com.yowyob.hh.application.port.in.Acteur;

/** Authentification d'une requête : le principal est l'{@link Acteur} (injecté via @AuthenticationPrincipal). */
public class HhAuthentication extends AbstractAuthenticationToken {

    private final Acteur acteur;
    private final String jeton;

    public HhAuthentication(Acteur acteur, String jeton) {
        super(acteur.autorites().stream().map(SimpleGrantedAuthority::new).toList());
        this.acteur = acteur;
        this.jeton = jeton;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return jeton;
    }

    @Override
    public Acteur getPrincipal() {
        return acteur;
    }
}
