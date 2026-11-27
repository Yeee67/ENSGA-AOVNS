package cc.c3q.algo.evolve.fms.bean;

import java.util.ArrayList;
import java.util.List;

public class FMSProcess
{
	public List<FMSOperation> operations;	//每个可选操作的设备没有顺序

	public List<FMSOrder> preJob;

	public FMSProcess() {
		super();
	}
	public FMSProcess(List<FMSOperation> operations) {
		this(operations, new ArrayList<FMSOrder>());
	}
	public FMSProcess(List<FMSOperation> operations, List<FMSOrder> preJob) {
		super();
		this.operations = operations;
		this.preJob = preJob;
	}
	
	@Override
	public String toString() {
		return "FMSProcess [operations=" + operations + "preJob=" + preJob + "]";
	}
}
