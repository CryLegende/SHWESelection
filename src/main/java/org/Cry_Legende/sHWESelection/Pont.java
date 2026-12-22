package org.Cry_Legende.sHWESelection;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * Les quelques rouages du serveur qu'il faut pour montrer une entité à un seul joueur sans qu'elle existe dans le monde :
 * lire ses données, fabriquer les paquets d'apparition et de retrait, les envoyer. Tout est cherché une fois par son nom
 * Mojang : c'est le serveur qui écrit les données de l'entité, le plugin ne connaît ni le protocole ni les numéros de
 * champs. Sur un serveur où un nom manque, {@link #creer()} échoue et le plugin n'affiche rien.
 */
final class Pont {

    private final MethodHandle getHandle;
    private final MethodHandle getEntityData;
    private final MethodHandle getType;
    private final MethodHandle nonDefault;
    private final MethodHandle newAdd;
    private final MethodHandle newData;
    private final MethodHandle newRemove;
    private final MethodHandle newBundle;
    private final MethodHandle getConnection;
    private final MethodHandle send;
    private final Object immobile;

    private Pont() throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        String craftBukkit = Bukkit.getServer().getClass().getPackage().getName();

        Method handle = Class.forName(craftBukkit + ".entity.CraftEntity").getMethod("getHandle");
        Class<?> entity = handle.getReturnType();
        getHandle = lookup.unreflect(handle);

        Method entityData = entity.getMethod("getEntityData");
        getEntityData = lookup.unreflect(entityData);
        nonDefault = lookup.unreflect(entityData.getReturnType().getMethod("getNonDefaultValues"));

        Method type = entity.getMethod("getType");
        getType = lookup.unreflect(type);

        ClassLoader serveur = entity.getClassLoader();
        Class<?> vec3 = Class.forName("net.minecraft.world.phys.Vec3", true, serveur);
        immobile = vec3.getField("ZERO").get(null);

        String paquets = "net.minecraft.network.protocol.game.";
        newAdd = lookup.findConstructor(Class.forName(paquets + "ClientboundAddEntityPacket", true, serveur),
                MethodType.methodType(void.class, int.class, UUID.class, double.class, double.class, double.class,
                        float.class, float.class, type.getReturnType(), int.class, vec3, double.class));
        newData = lookup.findConstructor(Class.forName(paquets + "ClientboundSetEntityDataPacket", true, serveur),
                MethodType.methodType(void.class, int.class, List.class));
        newRemove = lookup.findConstructor(Class.forName(paquets + "ClientboundRemoveEntitiesPacket", true, serveur),
                MethodType.methodType(void.class, int[].class));
        newBundle = lookup.findConstructor(Class.forName(paquets + "ClientboundBundlePacket", true, serveur),
                MethodType.methodType(void.class, Iterable.class));

        Class<?> serverPlayer = Class.forName(craftBukkit + ".entity.CraftPlayer").getMethod("getHandle").getReturnType();
        Field connection = serverPlayer.getField("connection");
        getConnection = lookup.unreflectGetter(connection);
        send = lookup.unreflect(connection.getType().getMethod("send", Class.forName("net.minecraft.network.protocol.Packet", true, serveur)));
    }

    /** @throws ReflectiveOperationException quand ce serveur n'expose pas ce qu'il faut */
    static Pont creer() throws ReflectiveOperationException {
        return new Pont();
    }

    /** Les deux paquets d'une entité fabriquée mais jamais posée dans le monde : son apparition, puis son état. */
    void apparition(Entity entite, List<Object> dans) {
        try {
            Object handle = getHandle.invoke(entite);
            dans.add(newAdd.invoke(entite.getEntityId(), entite.getUniqueId(), entite.getLocation().getX(), entite.getLocation().getY(),
                    entite.getLocation().getZ(), 0f, 0f, getType.invoke(handle), 0, immobile, 0.0d));
            List<?> valeurs = (List<?>) nonDefault.invoke(getEntityData.invoke(handle));
            if (valeurs != null && !valeurs.isEmpty()) {
                dans.add(newData.invoke(entite.getEntityId(), valeurs));
            }
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    Object retrait(int[] ids) {
        try {
            return newRemove.invoke(ids);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** Plusieurs paquets que le client applique dans la même image. */
    Object lot(List<Object> paquets) {
        try {
            return paquets.size() == 1 ? paquets.get(0) : newBundle.invoke((Iterable<Object>) paquets);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** La connexion d'un joueur, à garder le temps de sa session ; null s'il n'en a pas encore. */
    Object connexion(Player joueur) {
        try {
            return getConnection.invoke(getHandle.invoke(joueur));
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    void envoyer(Object connexion, Object paquet) {
        try {
            send.invoke(connexion, paquet);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    private static RuntimeException echec(Throwable e) {
        if (e instanceof RuntimeException r) {
            return r;
        }
        if (e instanceof Error err) {
            throw err;
        }
        return new IllegalStateException(e);
    }
}
