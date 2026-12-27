package oshi;

import oshi.hardware.HardwareAbstractionLayer;

public class SystemInfo {
    public HardwareAbstractionLayer getHardware() { return new HardwareAbstractionLayer(); }
}
