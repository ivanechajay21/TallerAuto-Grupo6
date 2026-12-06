package com.sigtm.backend.config;

import com.sigtm.backend.model.Permiso;
import com.sigtm.backend.model.Rol;
import com.sigtm.backend.model.ServicioCatalogo;
import com.sigtm.backend.model.Usuario;
import com.sigtm.backend.repository.ConfiguracionRepository;
import com.sigtm.backend.repository.ItemCatalogoRepository;
import com.sigtm.backend.repository.MovimientoInventarioRepository;
import com.sigtm.backend.repository.PermisoRepository;
import com.sigtm.backend.repository.ProductoRepository;
import com.sigtm.backend.repository.RolRepository;
import com.sigtm.backend.repository.ServicioCatalogoRepository;
import com.sigtm.backend.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Pruebas de la siembra de permisos de {@link DataInitializer}.
 *
 * <p>Verifican que el catálogo resultante es de 71 permisos, que incluye las cuatro
 * acciones de escritura de roles ({@code ROLES:CREAR/EDITAR/ELIMINAR/ASIGNAR}) y que,
 * durante la siembra, solo {@code ROLE_ADMIN} las recibe: {@code ROLE_MANAGER} conserva
 * {@code ROLES:VER} pero no puede gestionar roles.</p>
 */
@ExtendWith(MockitoExtension.class)
class DataInitializerPermisosTest {

    private static final List<String> NOMBRES_ROL = List.of(
            "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_RECEPTIONIST", "ROLE_MECHANIC", "ROLE_STOREKEEPER");

    private static final Set<String> ROLES_ESCRITURA = Set.of(
            "ROLES:CREAR", "ROLES:EDITAR", "ROLES:ELIMINAR", "ROLES:ASIGNAR");

    @Mock
    private UsuarioRepository userRepository;
    @Mock
    private RolRepository roleRepository;
    @Mock
    private ServicioCatalogoRepository serviceCatalogRepository;
    @Mock
    private PermisoRepository permissionRepository;
    @Mock
    private ConfiguracionRepository settingsRepository;
    @Mock
    private ItemCatalogoRepository catalogItemRepository;
    @Mock
    private ProductoRepository productRepository;
    @Mock
    private MovimientoInventarioRepository transactionRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private DataInitializer initializer;

    private final Map<String, Rol> roles = new LinkedHashMap<>();
    private final List<Permiso> savedPermissions = new ArrayList<>();

    @BeforeEach
    void prepararSiembra() {
        ReflectionTestUtils.setField(initializer, "seedEnabled", true);

        long id = 1;
        for (String nombre : NOMBRES_ROL) {
            Rol rol = Rol.builder().id(id++).name(nombre).permissions(new HashSet<>()).build();
            roles.put(nombre, rol);
            when(roleRepository.findByName(nombre)).thenReturn(Optional.of(rol));
        }

        // Usuarios y catálogos ya existentes: la siembra se salta su creación.
        when(userRepository.findByUsername(anyString())).thenReturn(Optional.of(Usuario.builder().build()));
        when(serviceCatalogRepository.findByCode(anyString()))
                .thenReturn(Optional.of(ServicioCatalogo.builder().build()));
        when(productRepository.count()).thenReturn(1L);
        when(settingsRepository.count()).thenReturn(1L);
        when(catalogItemRepository.count()).thenReturn(1L);

        // Catálogo de permisos vacío: se crean los 71 permisos de la siembra.
        when(permissionRepository.findByCode(anyString())).thenReturn(Optional.empty());
        when(permissionRepository.save(any(Permiso.class))).thenAnswer(inv -> {
            Permiso permiso = inv.getArgument(0);
            savedPermissions.add(permiso);
            return permiso;
        });
        when(permissionRepository.findAll()).thenAnswer(inv -> new ArrayList<>(savedPermissions));
        when(roleRepository.save(any(Rol.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Set<String> codigosDe(Rol rol) {
        return rol.getPermissions().stream().map(Permiso::getCode).collect(Collectors.toSet());
    }

    @Test
    @DisplayName("la siembra publica 71 permisos e incluye las cuatro acciones de gestión de ROLES")
    void siembra_catalogoConGestionDeRoles() throws Exception {
        initializer.run();

        assertEquals(71, savedPermissions.size());
        Set<String> codigos = savedPermissions.stream().map(Permiso::getCode).collect(Collectors.toSet());
        assertTrue(codigos.contains("ROLES:VER"));
        assertTrue(codigos.containsAll(ROLES_ESCRITURA));
        assertTrue(codigos.contains("ABASTECIMIENTO:VER"));
        assertTrue(codigos.contains("ABASTECIMIENTO:CREAR"));
        assertTrue(codigos.contains("ABASTECIMIENTO:EDITAR"));
        assertTrue(codigos.contains("ABASTECIMIENTO:ELIMINAR"));
        assertTrue(codigos.contains("MONITOREO:VER"));
    }

    @Test
    @DisplayName("ADMIN recibe la gestión de roles y MANAGER solo ROLES:VER")
    void siembra_managerSinEscrituraDeRoles() throws Exception {
        initializer.run();

        Set<String> admin = codigosDe(roles.get("ROLE_ADMIN"));
        Set<String> manager = codigosDe(roles.get("ROLE_MANAGER"));

        assertTrue(admin.containsAll(ROLES_ESCRITURA), "ADMIN debe recibir los cuatro permisos de gestión");
        assertTrue(manager.contains("ROLES:VER"), "MANAGER conserva la lectura de roles");
        ROLES_ESCRITURA.forEach(codigo ->
                assertFalse(manager.contains(codigo), "MANAGER no debe recibir " + codigo));

        assertEquals(71, admin.size());
        assertEquals(67, manager.size());
        assertTrue(codigosDe(roles.get("ROLE_STOREKEEPER")).contains("ABASTECIMIENTO:VER"));
    }
}
