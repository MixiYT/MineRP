package minerp.client.gui;

public final class DesktopAssertions {
	private DesktopAssertions() {}

	public static boolean jobsOpen() {
		return DeviceScreen.current() instanceof MineJobsScreen;
	}

	public static boolean healthOpen() {
		return DeviceScreen.current() instanceof MedicalScreen;
	}
}
