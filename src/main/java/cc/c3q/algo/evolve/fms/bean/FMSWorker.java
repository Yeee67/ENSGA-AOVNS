package cc.c3q.algo.evolve.fms.bean;

import java.util.ArrayList;
import java.util.List;

public class FMSWorker
{
    public  String name; //工人
    public double fgrate;    //疲劳率
    public double effect;   //工人加工效率
    public double μ ;  //工人疲劳恢复

    public FMSWorker() {
        super();
    }
    public FMSWorker(String name,double fgrate,double effect,double μ) {
        super();
        this.name = name;
        this.fgrate=fgrate;
        this.effect=effect;
        this.μ = μ;
    }

    //内存映射，故必须使用原始的方法
    @Override
    public final int hashCode()
    {
        return super.hashCode();
    }
    @Override
    public final boolean equals(Object obj)
    {
        return super.equals(obj);
    }


    @Override
    public String toString() {
        return "FMSWorker [workername=" + name + ", fgrate=" + fgrate + "]";
    }
}
