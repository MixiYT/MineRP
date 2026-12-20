package minerp.data;

public class ChargeTest {
	public static void main(String[] args) {
		int level=DeviceCharge.FULL;
		for(int i=0;i<3600;i++) level=DeviceCharge.next(level,false,true);
		assert level==0;
		assert DeviceCharge.next(level,false,true)==0;
		for(int i=0;i<300;i++) level=DeviceCharge.next(level,true,false);
		assert level==DeviceCharge.FULL;
		assert DeviceCharge.next(30,false,false)==30;
		assert DeviceCharge.next(30,true,true)>30;
		assert DeviceCharge.indicator(1,false)==1;
		assert DeviceCharge.indicator(3600,true)==228;
		System.out.println("Charge checks passed");
	}
}
