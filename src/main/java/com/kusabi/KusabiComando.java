package com.kusabi;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/** Comandos administrativos do Kusabimaru. */
public class KusabiComando extends CommandBase {
    @Override
    public String getName() {
        return "kusabi";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/kusabi templo";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
            throws CommandException {
        if (args.length != 1 || !"templo".equalsIgnoreCase(args[0])) {
            throw new CommandException("Uso: /kusabi templo");
        }

        World world = sender.getEntityWorld();
        if (world.isRemote || world.provider.getDimension() != 0) {
            throw new CommandException("O Templo Dilapidado só pode ser gerado no mundo normal.");
        }

        BlockPos referencia = sender.getPosition();
        if (sender.getCommandSenderEntity() != null) {
            referencia = referencia.offset(sender.getCommandSenderEntity().getHorizontalFacing(), 8);
        }

        BlockPos localEscultor = KusabiMundo.gerarTemploDilapidado(world, referencia);

        // Representação inicial do Escultor: aldeão persistente e nomeado.
        // A estrutura e o NPC são gerados juntos pelo comando.
        EntityVillager escultor = new EntityVillager(world);
        escultor.setPosition(localEscultor.getX() + 0.5D,
                localEscultor.getY(), localEscultor.getZ() + 0.5D);
        escultor.setCustomNameTag("Escultor");
        escultor.setAlwaysRenderNameTag(true);
        escultor.setProfession(3);
        escultor.setNoAI(true);
        world.spawnEntity(escultor);

        sender.sendMessage(new TextComponentString(
                "Templo Dilapidado gerado. O Escultor está no salão principal."));
    }
}
