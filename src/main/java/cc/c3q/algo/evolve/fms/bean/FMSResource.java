package cc.c3q.algo.evolve.fms.bean;

import java.util.ArrayList;
import java.util.List;

public class FMSResource
{
	public final String name, type;
	public final long delay;
	public final int workshop;
	public final double workpower, freepower;
	public final List<FMSWorker> workers;
	protected final int hashcode;

	public FMSResource(final String name, final String type)
	{
		this(name, type, 0, 0);
	}
	public FMSResource(final String name, final String type, long delay)
	{
		this(name, type, delay, 0);
	}
	public FMSResource(final String name, final String type, long delay, int workshop)
	{
		this(name, type, delay, 0, 0d, 0d);
	}
	public FMSResource(final String name, final String type, long delay, int workshop, double workpower, double freepower)
	{
		if(name == null) throw new IllegalArgumentException("name of FMSresource cannot be null");
		if(type == null) throw new IllegalArgumentException("type of FMSresource cannot be null");
		
		this.name = name;
		this.type = type;
		this.delay = delay;
		this.workshop = workshop;
		this.workpower = workpower;
		this.freepower = freepower;
		this.workers = new ArrayList<>();
		this.hashcode = name.hashCode();
	}

	public void addWorker (FMSWorker worker){
		workers.add(worker);
	}
	
	@Override
	public int hashCode()
	{
		return hashcode;
	}

	@Override
	public boolean equals(Object obj)
	{
		if (this == obj) return true;
		if (obj == null) return false;
		if (getClass() != obj.getClass()) return false;
		
		FMSResource other = (FMSResource) obj;
		if (!name.equals(other.name)) return false;
		if (!type.equals(other.type)) return false;
		
		return true;
	}

	@Override
	public String toString() {
		return "FMSResource [name=" + name + ", type=" + type + ", hashcode=" + hashcode + "]";
	}
}
