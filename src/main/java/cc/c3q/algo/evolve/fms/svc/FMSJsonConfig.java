package cc.c3q.algo.evolve.fms.svc;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import cc.c3q.algo.evolve.fms.bean.*;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;

import cc.c3q.algo.evolve.fms.tool.Tool;
import cc.c3q.json.jackson.JsonFormatException;

public class FMSJsonConfig
{
	public static boolean useInsert = true;
	public static FMSGeneTool readConfig(final String jsonText,int tag, int workmode) throws JsonFormatException, IllegalArgumentException
	{
		JsonNode json = Tool.toNode(jsonText);
		if(workmode == -1) workmode = json.path("type").asInt(2);

		DeviceManager dm = new DeviceManager(useInsert);
		JsonNode resource = json.path("resource");
		if(resource.isObject()) {
			Iterator<Map.Entry<String, JsonNode>> fields = resource.fields();
			while(fields.hasNext())
			{
				Map.Entry<String, JsonNode> l = fields.next();
				String name = l.getKey();
				JsonNode value = l.getValue();
				if(value.isArray()) {
					int num = value.required(0).asInt();
					long delay = value.path(1).asLong(0);
					int workshop = value.path(2).asInt(0);
					double workpower = value.path(3).asDouble(0d);
					double freepower = value.path(4).asDouble(0d);
					for(int i=1; i<=num; i++)
					{
						dm.addDevice(new FMSResource(name+":"+i, name, delay, workshop, workpower, freepower));
					}
				} else {
					int num = value.asInt();
					for(int i=1; i<=num; i++) dm.addDevice(new FMSResource(name+":"+i, name));
				}
			}
		}
		JsonNode resource_exists = json.path("resource-exists");
		if(resource_exists.isArray()) {
			Iterator<JsonNode> arr = resource_exists.elements();
			while(arr.hasNext())
			{
				JsonNode node = arr.next();
				String type = node.required(0).asText();
				String name = node.required(1).asText();
				long delay = node.path(2).asLong(0);
				int workshop = node.path(3).asInt(0);
				double workpower = node.path(4).asDouble(0d);
				double freepower = node.path(5).asDouble(0d);

				dm.addDevice(new FMSResource(name, type, delay, workshop, workpower, freepower));
			}
		}

		JsonNode missions = json.required("missions");
		List<FMSMission> ms = new ArrayList<FMSMission>(missions.size());
		for(int i=0; i<missions.size(); i++)
		{
			JsonNode mission = missions.required(i);
			FMSMission m = new FMSMission();
			m.level = mission.path("type").asInt(1);
			m.expect = mission.path("expect").asLong(1000000);
			m.name = mission.path("name").asText("<noname>");
			//if(workmode != 3) {m.level = 1; m.expectTimestamp = Long.MAX_VALUE;}

			JsonNode orders = mission.required("orders");
			m.orders = new ArrayList<FMSOrder>(orders.size());
			for(int j=0; j<orders.size(); j++)
			{
				JsonNode order = orders.required(j);
				FMSOrder o = new FMSOrder();
				o.count = order.path("count").asInt(1);
				o.product = order.required("product").asText();

				JsonNode exists = order.path("exists");
				if(exists.isArray()) {
					o.exists = new ArrayList<FMSOrder.Exist>(exists.size());
					Iterator<JsonNode> arr = exists.elements();
					while(arr.hasNext())
					{
						JsonNode node = arr.next();
						int step = node.required(0).asInt();
						String name = node.required(1).asText();
						long delay = node.path(2).asLong(0);
						o.exists.add(new FMSOrder.Exist(step, name, delay));
					}
				}
				JsonNode processes = order.required("processes");
				o.processes = new ArrayList<FMSProcess>(processes.size());
				for(int k=0; k<processes.size(); k++)
				{

					FMSProcess p = new FMSProcess();
					p.operations = new ArrayList<FMSOperation>();

					JsonNode operations = processes.required(k);
					Iterator<Map.Entry<String, JsonNode>> operations_fields = operations.fields();
					while(operations_fields.hasNext())
					{
						Map.Entry<String, JsonNode> l = operations_fields.next();
						String device = l.getKey();
						Long time = l.getValue().asLong();
						int clen = p.operations.size();

						FMSResource[] devices = dm.getDevice();
						for(int c=0; c<devices.length; c++)
						{
							if(devices[c].type.equals(device)) p.operations.add(new FMSOperation(c,time));
						}
						if(p.operations.size() == clen) {
							String msg = device + " required by " + o.product+ " on process " +(k+1)+ " is not defined";
							throw new IllegalArgumentException(msg);
						}
					}
					o.processes.add(p);
				}
				m.orders.add(o);
			}
			ms.add(m);
		}

		FMSGeneTool geneTool = new FMSGeneTool(dm, ms);
		geneTool.offset = json.path("record-offset").asLong(0);

		JsonNode record = json.path("record");
		if(record.isArray()) {
			geneTool.record = Tool.jf.toList(record, FMSTasktable.class);
		}
		return geneTool;
	}
	public static FMSGeneTool readConfig(final String jsonText, int workmode) throws JsonFormatException, IllegalArgumentException
	{
		/*
			"resource" : {name : [num(1), *delay(0), *workshop(0), *workpower, *freepower]},
			"missions" : [{
				"name"   : "文件名",
				"type"   : 1, (正整数：1普通任务，2关重任务，3加急任务),
				"expect" : 1000000,
				"orders" : [{
					"count"     : 1,
					"exists"	: [[next-step, name, delay]],
					"product"   : "",
					"processes" : [
						{
							device : time,
							preprocess: process,
						}
					]
				}]
			}],


		*/
		JsonNode json = Tool.toNode(jsonText);
		if(workmode == -1) workmode = json.path("type").asInt(2);

		WorkerManager wm = new WorkerManager();
		JsonNode workers = json.path("Workers");
		if(workers.isObject()) {
			Iterator<Map.Entry<String, JsonNode>> fields = workers.fields();
			while(fields.hasNext())
			{
				Map.Entry<String, JsonNode> l = fields.next();
				String name = l.getKey();
				JsonNode arr = l.getValue();
				int size = arr.size();

				// 假设最后两个数分别为疲劳值和效率值
				double fatigue;
				double effect;
				double μ;
				if(size >= 3) {
					fatigue = arr.required(size-3).asDouble();
					effect = arr.required(size-2).asDouble();
					μ = arr.required(size-1).asDouble();
				} else {
					// 若没有提供效率值，则使用默认值 1.0
					fatigue = arr.required(size-1).asDouble();
					effect = 1.0;
					μ = 1.0;
				}

				wm.addWorker(new FMSWorker(name, fatigue, effect,μ));
			}
		}

		DeviceManager dm = new DeviceManager(useInsert);
		JsonNode resource = json.path("resource");
		if(resource.isObject()) {
			Iterator<Map.Entry<String, JsonNode>> fields = resource.fields();
			while(fields.hasNext())
			{
				Map.Entry<String, JsonNode> l = fields.next();
				String name = l.getKey();
				JsonNode value = l.getValue();
				if(value.isArray()) {
					int num = value.required(0).asInt();
					long delay = value.path(1).asLong(0);
					int workshop = value.path(2).asInt(0);
					double workpower = value.path(3).asDouble(0d);
					double freepower = value.path(4).asDouble(0d);
					for(int i=1; i<=num; i++)
					{
						dm.addDevice(new FMSResource(name+":"+i, name, delay, workshop, workpower, freepower));
					}
				} else {
					int num = value.asInt();
					for(int i=1; i<=num; i++) dm.addDevice(new FMSResource(name+":"+i, name));
				}
			}
		}
		JsonNode resource_exists = json.path("resource-exists");
		if(resource_exists.isArray()) {
			Iterator<JsonNode> arr = resource_exists.elements();
			while(arr.hasNext())
			{
				JsonNode node = arr.next();
				String type = node.required(0).asText();
				String name = node.required(1).asText();
				long delay = node.path(2).asLong(0);
				int workshop = node.path(3).asInt(0);
				double workpower = node.path(4).asDouble(0d);
				double freepower = node.path(5).asDouble(0d);
				
				dm.addDevice(new FMSResource(name, type, delay, workshop, workpower, freepower));
			}
		}

		if(workers.isObject()) {
			Iterator<Map.Entry<String, JsonNode>> fields = workers.fields();
			while(fields.hasNext())
			{
				Map.Entry<String, JsonNode> l = fields.next();
				String name = l.getKey();
				JsonNode arr = l.getValue();
				int size = arr.size();

				FMSResource[] devices = dm.getDevice();
				FMSWorker[] works = wm.getWorker();
				for(int i=0;i<size-1;i++){
					String ma=arr.required(i).asText();
					for (FMSResource device : devices) if (device.type.equals(ma)) {
						for (FMSWorker work : works) if (work.name.equals(name)) {
							device.addWorker(work);
						}
					}
				}
			}
		}


		JsonNode missions = json.required("missions");
		List<FMSMission> ms = new ArrayList<FMSMission>(missions.size());
		for(int i=0; i<missions.size(); i++)
		{
			JsonNode mission = missions.required(i);
			FMSMission m = new FMSMission();
			m.level = mission.path("type").asInt(1);
			m.expect = mission.path("expect").asLong(1000000);
			m.name = mission.path("name").asText("<noname>");
			//if(workmode != 3) {m.level = 1; m.expectTimestamp = Long.MAX_VALUE;}
			
			JsonNode orders = mission.required("orders");
			m.orders = new ArrayList<FMSOrder>(orders.size());
			for(int j=0; j<orders.size(); j++)
			{
				JsonNode order = orders.required(j);
				FMSOrder o = new FMSOrder();
				o.count = order.path("count").asInt(1);
				o.product = order.required("product").asText();
				
				JsonNode exists = order.path("exists");
				if(exists.isArray()) {
					o.exists = new ArrayList<FMSOrder.Exist>(exists.size());
					Iterator<JsonNode> arr = exists.elements();
					while(arr.hasNext())
					{
						JsonNode node = arr.next();
						int step = node.required(0).asInt();
						String name = node.required(1).asText();
						long delay = node.path(2).asLong(0);
						o.exists.add(new FMSOrder.Exist(step, name, delay));
					}
				}
				JsonNode processes = order.required("processes");
				o.processes = new ArrayList<FMSProcess>(processes.size());
				for(int k=0; k<processes.size(); k++)
				{
					FMSProcess p = new FMSProcess();
					p.operations = new ArrayList<FMSOperation>();
					p.preJob = new ArrayList<FMSOrder>();

					JsonNode operations = processes.required(k);
					Iterator<Map.Entry<String, JsonNode>> operations_fields = operations.fields();
					while(operations_fields.hasNext())
					{
						Map.Entry<String, JsonNode> l = operations_fields.next();
						String device = l.getKey();
						if("prejob".equals(device)){
							if(l.getValue().isArray()) {
								Iterator<JsonNode> arr = l.getValue().elements();
								while(arr.hasNext())
								{
									JsonNode node = arr.next();
									int prejob_id = node.asInt();
									p.preJob.add(ms.get(prejob_id).orders.get(0));
								}
							} else {
								throw new IllegalArgumentException();
							}
						} else {
							long time = l.getValue().asLong();
							int clen = p.operations.size();

							FMSResource[] devices = dm.getDevice();
							for (int c = 0; c < devices.length; c++) {
								if (devices[c].type.equals(device)) p.operations.add(new FMSOperation(c, time));
							}
							if (p.operations.size() == clen) {
								String msg = device + " required by " + o.product + " on process " + (k + 1) + " is not defined";
								throw new IllegalArgumentException(msg);
							}
						}
					}
					o.processes.add(p);
				}
				m.orders.add(o);
			}
			ms.add(m);
		}
		
		JsonNode wstimeNode = json.path("wstime");
		JsonNode dttimeNode = json.path("dttime");
		if(wstimeNode.isArray() && dttimeNode.isArray()) {
			long[][] ws = new long[wstimeNode.size()][];
			for(int i=0; i<ws.length; i++)
			{
				JsonNode row = wstimeNode.required(i);
				long[] arr = new long[row.size()];
				
				for(int j=0; j<arr.length; j++) arr[j] = row.required(j).asLong();
				ws[i] = arr;
			}
			long[][] dt = new long[dttimeNode.size()][];
			for(int i=0; i<dt.length; i++)
			{
				JsonNode row = dttimeNode.required(i);
				long[] arr = new long[row.size()];
				
				for(int j=0; j<arr.length; j++) arr[j] = row.required(j).asLong();
				dt[i] = arr;
			}
			dm.setDeliverTime(dt, ws);
		}
		
		FMSGeneTool geneTool = new FMSGeneTool(wm,dm, ms);
		geneTool.offset = json.path("record-offset").asLong(0);
		
		JsonNode record = json.path("record");
		if(record.isArray()) {
			geneTool.record = Tool.jf.toList(record, FMSTasktable.class);
		}
		return geneTool;
	}

	public static FMSGeneTool readConfig(final String jsonText) throws JsonFormatException
	{
		return readConfig(jsonText, -1);
	}
	public static FMSGeneTool readConfig(final String filePath, final String encoding) throws IOException
	{
		File file = new File(filePath);
		int filelength = (int) file.length();
		
		byte[] filecontent = new byte[filelength];
		FileInputStream in = new FileInputStream(file);
		in.read(filecontent);
		in.close();
		
		String jsonText = new String(filecontent, encoding);
		filecontent = null;
		
		return readConfig(jsonText);
	}
	
	public static String saveConfig(FMSGeneTool geneTool)
	{
		DeviceManager dm = geneTool.deviceManager;
		
		FMSResource[] device = dm.getDevice();
		int maxShop = 0;
		for(FMSResource d : device) if(d.workshop > maxShop) maxShop = d.workshop;
		
		long[][] dt = dm.getDT(), ws = dm.getWS();
		
		HashMap<String, Object> json = new HashMap<String, Object>();
		json.put("workshop", ws);
		json.put("deliver", dt);
		json.put("device", device);
		json.put("mission", geneTool.missions);
		
		ObjectMapper mapper = new ObjectMapper();
		mapper.enable(SerializationFeature.INDENT_OUTPUT);
		SimpleModule module = new SimpleModule();  
		module.addSerializer(FMSProcess.class, new ProcessArraySerializer(dm));  
		mapper.registerModule(module);  
		try {
			return mapper.writeValueAsString(json);
		} catch (JsonProcessingException e) {
			throw new JsonFormatException(e);
		}
	}
	
	public static class ProcessArraySerializer extends JsonSerializer<FMSProcess>
	{
		public final DeviceManager dm;
		public ProcessArraySerializer(DeviceManager dm)
		{
			this.dm = dm;
		}
		@Override
		public void serialize(FMSProcess value, JsonGenerator gen, SerializerProvider serializers) throws IOException
		{
			gen.writeStartArray();
			for(FMSOperation op : value.operations)
			{
				String type = dm.getDevice(op.i_device).type;
				
				gen.writeStartObject();
				gen.writeStringField("resource", type);
				gen.writeNumberField("time", op.time);
				gen.writeEndObject(); 
			}
			gen.writeEndArray();
		}
	}
	
	public static class ProcessSerializer extends JsonSerializer<FMSProcess>
	{
		public final DeviceManager dm;
		public ProcessSerializer(DeviceManager dm)
		{
			this.dm = dm;
		}
		@Override
		public void serialize(FMSProcess value, JsonGenerator gen, SerializerProvider serializers) throws IOException
		{
			gen.writeStartObject();
			for(FMSOperation op : value.operations)
			{
				String type = dm.getDevice(op.i_device).type;
				gen.writeNumberField(type, op.time);
			}
			gen.writeEndObject();  
		}
	}
}
