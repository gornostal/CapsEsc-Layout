import android.view.InputDevice;
import java.lang.reflect.Method;

/**
 * Assigns a keyboard layout to any input device, including built-in ones that
 * the settings UI does not list (such as the gpio-keys side buttons).
 * Runs as the adb shell user, which holds SET_KEYBOARD_LAYOUT; see setlayout.sh.
 *
 *   list                         input devices, available layouts, current choices
 *   set <device name> <layout>   set the layout (descriptor or a unique substring)
 *   clear <device name>          remove the layout choice from the device
 */
public class SetLayout {
    static Object im;
    static Class<?> imClass, idClass;

    public static void main(String[] args) throws Exception {
        imClass = Class.forName("android.hardware.input.InputManager");
        idClass = Class.forName("android.hardware.input.InputDeviceIdentifier");
        im = imClass.getMethod("getInstance").invoke(null);
        String cmd = args.length > 0 ? args[0] : "list";
        if (cmd.equals("list")) {
            list();
        } else if (cmd.equals("set") && args.length == 3) {
            InputDevice dev = findDevice(args[1]);
            String layout = findLayout(args[2]);
            Object id = identifier(dev);
            String current = current(id);
            if (current != null && !current.equals(layout)) call("removeKeyboardLayoutForInputDevice", id, current);
            call("addKeyboardLayoutForInputDevice", id, layout);
            call("setCurrentKeyboardLayoutForInputDevice", id, layout);
            System.out.println(dev.getName() + " -> " + current(id));
        } else if (cmd.equals("clear") && args.length == 2) {
            InputDevice dev = findDevice(args[1]);
            Object id = identifier(dev);
            String current = current(id);
            if (current != null) call("removeKeyboardLayoutForInputDevice", id, current);
            System.out.println(dev.getName() + " -> " + current(id));
        } else {
            System.err.println("usage: list | set <device name> <layout> | clear <device name>");
            System.exit(2);
        }
    }

    static void list() throws Exception {
        System.out.println("Devices (name: current layout):");
        for (int devId : InputDevice.getDeviceIds()) {
            InputDevice dev = InputDevice.getDevice(devId);
            if (dev == null || dev.isVirtual()) continue;
            if ((dev.getSources() & InputDevice.SOURCE_KEYBOARD) != InputDevice.SOURCE_KEYBOARD) continue;
            System.out.println("  " + dev.getName() + ": " + current(identifier(dev)));
        }
        System.out.println("Layouts:");
        for (Object kl : layouts()) {
            System.out.println("  " + desc(kl) + "  (" + kl.getClass().getMethod("getLabel").invoke(kl) + ")");
        }
    }

    static Object[] layouts() throws Exception {
        return (Object[]) imClass.getMethod("getKeyboardLayouts").invoke(im);
    }

    static String desc(Object kl) throws Exception {
        return (String) kl.getClass().getMethod("getDescriptor").invoke(kl);
    }

    static String findLayout(String query) throws Exception {
        String match = null;
        for (Object kl : layouts()) {
            String d = desc(kl);
            if (d.equals(query)) return d;
            if (d.contains(query)) {
                if (match != null) throw new IllegalArgumentException("layout '" + query + "' is ambiguous");
                match = d;
            }
        }
        if (match == null) throw new IllegalArgumentException("no layout matches '" + query + "'");
        return match;
    }

    static InputDevice findDevice(String name) {
        for (int devId : InputDevice.getDeviceIds()) {
            InputDevice dev = InputDevice.getDevice(devId);
            if (dev != null && !dev.isVirtual() && dev.getName().equals(name)) return dev;
        }
        throw new IllegalArgumentException("no input device named '" + name + "'");
    }

    static Object identifier(InputDevice dev) throws Exception {
        return InputDevice.class.getMethod("getIdentifier").invoke(dev);
    }

    static String current(Object id) throws Exception {
        return (String) call("getCurrentKeyboardLayoutForInputDevice", id);
    }

    static Object call(String name, Object id, Object... rest) throws Exception {
        Class<?>[] types = new Class<?>[1 + rest.length];
        Object[] values = new Object[1 + rest.length];
        types[0] = idClass;
        values[0] = id;
        for (int i = 0; i < rest.length; i++) {
            types[i + 1] = String.class;
            values[i + 1] = rest[i];
        }
        Method m = imClass.getMethod(name, types);
        return m.invoke(im, values);
    }
}
