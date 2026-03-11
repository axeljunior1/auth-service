package com.authservice.domain.port;

import com.authservice.domain.model.Role;

import java.util.Set;

/**
 * Port de lecture des rôles (résolution par noms pour attribution aux utilisateurs).
 */
public interface RoleRepository {

    /**
     * Retourne les rôles dont le nom est dans la liste (ordre non garanti).
     * Les noms inexistants sont ignorés.
     */
    Set<Role> findByNames(Set<String> names);
}
