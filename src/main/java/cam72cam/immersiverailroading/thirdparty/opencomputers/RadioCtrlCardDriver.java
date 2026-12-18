package cam72cam.immersiverailroading.thirdparty.opencomputers;

import cam72cam.immersiverailroading.Config;
import cam72cam.immersiverailroading.IRItems;
import cam72cam.immersiverailroading.entity.Locomotive;
import cam72cam.immersiverailroading.items.ItemRadioCtrlCard;
import cam72cam.immersiverailroading.thirdparty.CommonAPI;
import cam72cam.mod.ModCore;
import cam72cam.mod.entity.EntityPool;
import cam72cam.mod.entity.ModdedEntity;
import li.cil.oc.api.Network;
import li.cil.oc.api.driver.DriverItem;
import li.cil.oc.api.driver.item.Slot;
import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Callback;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.network.ComponentConnector;
import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.api.network.ManagedEnvironment;
import li.cil.oc.api.network.Visibility;
import li.cil.oc.api.prefab.AbstractManagedEnvironment;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import java.util.UUID;

public class RadioCtrlCardDriver implements DriverItem {

	@Override
	public boolean worksWith(ItemStack stack) {
		if (stack != null && stack.getItem() == IRItems.ITEM_RADIO_CONTROL_CARD.internal) {
			return true;
		}
		return false;
	}

	@Override
	public ManagedEnvironment createEnvironment(ItemStack stack, EnvironmentHost host) {
		if (stack == null || stack.getItem() != IRItems.ITEM_RADIO_CONTROL_CARD.internal) {
			return null;
		}

		ItemRadioCtrlCard.Data data = new ItemRadioCtrlCard.Data(new cam72cam.mod.item.ItemStack(stack));
		if (data.linked == null) {
			return null;
		}

		// OC may create the component before the vehicle save has been restored.
		return new RadioCtrlCardManager(host, data.linked);
	}

	@Override
	public String slot(ItemStack stack) {
		return Slot.Card;
	}

	@Override
	public int tier(ItemStack stack) {
		// Should we bump the tier up? This component is quite powerful
		return 0;
	}

	@Override
	public NBTTagCompound dataTag(ItemStack stack) {
		return null;
	}

	public class RadioCtrlCardManager extends AbstractManagedEnvironment {
		private final EnvironmentHost host;
		private final UUID linked;
		private final ComponentConnector node;
		private String lastFailure;

		public RadioCtrlCardManager(EnvironmentHost host, UUID linked) {
			this.host = host;
			this.linked = linked;
			node = Network.newNode(this, Visibility.Network).withComponent("ir_remote_control", Visibility.Network).withConnector().create();
			setNode(node);
		}

		@Override
		public boolean canUpdate() {
			return false;
		}

		@Override
		public void update() {
			// Node node = this.node();
		}

		@Callback(doc = "function():table -- returns an info dump about the current car")
		public Object[] info(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				return new Object[] {
						api.info()
				};
			}
			return null;
		}

		@Callback(doc = "function():table -- returns an info dump about the current consist")
		public Object[] consist(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				return new Object[] {
						api.consist(true)
				};
			}
			return null;
		}

		@Callback(doc = "function():table -- gets the stock's tag")
		public Object[] getTag(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				return new Object[] { api.getTag() };
			}
			return null;
		}

		@Callback(doc = "function():table -- sets the stock's tag")
		public Object[] setTag(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				api.setTag(arguments.checkString(0));
			}
			return null;
		}

		@Callback(doc = "function(double) -- sets the locomotive throttle")
		public Object[] setThrottle(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				api.setThrottle(arguments.checkDouble(0));
			}
			return null;
		}
		@Callback(doc = "function(double) -- sets the locomotive reverser")
		public Object[] setReverser(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				api.setReverser(arguments.checkDouble(0));
			}
			return null;
		}

		// Match Simulation's pool-first identity, without searching other dimensions or old saves.
		private CommonAPI connect() {
			if (!(host.world() instanceof WorldServer server)) return null;
			cam72cam.mod.world.World world = cam72cam.mod.world.World.get(server);
			if (world == null || world.internal != server) return null;
			ModdedEntity pooled = Config.ConfigDebug.enableEntityPool ? EntityPool.get(world).getEntity(linked) : null;
			net.minecraft.entity.Entity entity = pooled != null ? pooled : server.getEntityFromUuid(linked);
			if (!(entity instanceof ModdedEntity stock) || stock.world != server || stock.isDead
					|| !(stock.getSelf() instanceof Locomotive loco)) {
				return unavailable("missing", server, -1);
			}

			CommonAPI api = new CommonAPI(loco);
			double distance = api.getPosition().distanceTo(new Vec3d(host.xPosition(), host.yPosition(), host.zPosition()));
			if (distance > Config.ConfigBalance.RadioRange) return unavailable("range", server, distance);
			if (!node.tryChangeBuffer(-Config.ConfigBalance.RadioCostPerMetre * distance)) {
				return unavailable("power", server, distance);
			}
			if (lastFailure != null) {
				ModCore.debug("[RadioCard] reconnected uuid=%s dim=%d pooled=%s", linked, world.getId(), pooled != null);
				lastFailure = null;
			}
			return api;
		}

		private CommonAPI unavailable(String reason, WorldServer server, double distance) {
			if (!reason.equals(lastFailure)) {
				ModCore.debug("[RadioCard] %s uuid=%s dim=%d distance=%.1f range=%d", reason, linked,
						server.provider.getDimension(), distance, Config.ConfigBalance.RadioRange);
				lastFailure = reason;
			}
			return null;
		}

		@Callback(doc = "function(double) -- sets the train brake")
		public Object[] setBrake(Context context, Arguments arguments) {
			return setTrainBrake(context, arguments);
		}
		@Callback(doc = "function(double) -- sets the train brake")
		public Object[] setTrainBrake(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				api.setTrainBrake(arguments.checkDouble(0));
			}
			return null;
		}
		@Callback(doc = "function(double) -- sets the independent brake")
		public Object[] setIndependentBrake(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				api.setIndependentBrake(arguments.checkDouble(0));
			}
			return null;
		}

		@Callback(doc = "function() -- fires the locomotive horn")
		public Object[] horn(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				api.setHorn(arguments.optInteger(0, 40));
			}
			return null;
		}
		@Callback(doc = "function() -- sets the locomotive bell")
		public Object[] bell(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				api.setBell(arguments.optInteger(0, 40));
			}
			return null;
		}

		@Callback(doc = "function():array -- returns the XYZ position of the locomotive")
		public Object[] getPos(Context context, Arguments args) {
			CommonAPI api = connect();
			if (api != null) {
				Vec3d pos = api.getPosition();
				return new Object[] { pos.x, pos.y, pos.z };
			}
			return null;
		}

		@Callback(doc = "function():araray -- returns the UUID of the bound loco")
		public Object[] getLinkUUID(Context context, Arguments args) {
			CommonAPI api = connect();
			if (api != null) {
				return new Object[] { api.getUniqueID() };
			}
			return new Object[] { null };
		}

        @Callback(doc = "function():boolean or nil -- gets the ignition state of bound diesel locomotive")
        public Object[] getIgnition(Context context, Arguments arguments) {
            CommonAPI api = connect();
            if (api != null) {
                return new Object[]{api.getIgnition()};
            }
            return null;
        }

		@Callback(doc = "function(boolean: on) -- sets the ignition of the bound diesel locomotive")
		public Object[] setIgnition(Context context, Arguments arguments) {
			CommonAPI api = connect();
			if (api != null) {
				api.setIgnition(arguments.checkBoolean(0));
			}
			return null;
		}

	}
}
