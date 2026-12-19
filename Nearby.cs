using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Text.Json;
namespace SyncPlay;

internal sealed class Nearby : IDisposable
{
    internal sealed class Device(string id)
    {
        public string Id => id;
        public string Name = "", Room = "", Seen = "", Waiting = "";
        public IPAddress Address = IPAddress.None;
        public double Last, Asked, Prompted = -10000;
        public override string ToString() => Name + (Room == "" ? "" : LanguageChoice.L("  ·  اتاق باز"));
    }
    const int Port = 43821;
    readonly string id = Guid.NewGuid().ToString("N");
    readonly UdpClient udp = new(AddressFamily.InterNetwork);
    readonly Action<string,string,string,string,IPAddress,string> receive;
    bool closed;
    public string RoomId = "";
    public Nearby(Action<string,string,string,string,IPAddress,string> handler)
    {
        receive = handler;
        udp.EnableBroadcast = true;
        udp.Client.SetSocketOption(SocketOptionLevel.Socket, SocketOptionName.ReuseAddress,true);
        udp.Client.Bind(new IPEndPoint(IPAddress.Any, Port));
        _ = Listen();
    }
    static bool Local(IPAddress a)
    {
        var b=a.GetAddressBytes();
        return b.Length==4 && (b[0]==10 || b[0]==172 && b[1] is >=16 and <=31 ||
            b[0]==192 && b[1]==168 || b[0]==100 && b[1] is >=64 and <=127);
    }
    public void Announce()
    {
        try {
            var targets = new HashSet<IPAddress>();
            foreach(var n in NetworkInterface.GetAllNetworkInterfaces().Where(n=>n.OperationalStatus==OperationalStatus.Up && n.NetworkInterfaceType is NetworkInterfaceType.Wireless80211 or NetworkInterfaceType.Ethernet))
            {
                var info=n.GetIPProperties();
                foreach(var a in info.UnicastAddresses.Where(a=>Local(a.Address) && a.PrefixLength is >0 and <31))
                    targets.Add(new IPAddress(a.Address.GetAddressBytes().Zip(a.IPv4Mask.GetAddressBytes(),(b,m)=>(byte)(b | ~m)).ToArray()));
                foreach(var g in info.GatewayAddresses.Where(g=>Local(g.Address))) targets.Add(g.Address);
            }
            foreach(var target in targets) Send(target,"","hi");
        } catch(NetworkInformationException) { }
    }
    public void Send(IPAddress address,string to,string kind,string? link=null)
    {
        if(closed)return;
        var uri=link==null?null:new Uri(link);
        var packet=JsonSerializer.SerializeToUtf8Bytes(new {sp=2,id,name=Environment.MachineName,kind,to,room=RoomId,
            key=uri?.AbsolutePath.Trim('/')??"",port=uri?.Port??0});
        try { udp.Send(packet,packet.Length,new IPEndPoint(address,Port)); }
        catch(SocketException) { }
    }
    static bool ValidId(string s) => s.Length==32 && s.All(c=>c is >= 'a' and <= 'f' or >= '0' and <= '9');
    async Task Listen()
    {
        while(!closed)
        {
            try
            {
                var packet=await udp.ReceiveAsync();
                var address=packet.RemoteEndPoint.Address;
                if(closed || packet.RemoteEndPoint.Port!=Port || !Local(address) || packet.Buffer.Length>=1024)continue;
                using var json=JsonDocument.Parse(packet.Buffer,new JsonDocumentOptions{MaxDepth=3});
                var data=json.RootElement;
                string Get(string field)=>data.TryGetProperty(field,out var prop)&&prop.ValueKind==JsonValueKind.String?prop.GetString()??"":"";
                string other=Get("id"), kind=Get("kind"), who=Get("name"), room=Get("room");
                if(!data.TryGetProperty("sp",out var version)||version.GetRawText()!="2" || other==id || !ValidId(other) ||
                   who.Length is <1 or >64 || who.Any(char.IsControl) || (room!=""&&!ValidId(room)) || (kind!="hi"&&Get("to")!=id))continue;
                if(kind=="hi") Send(address,other,"here");
                var link="";
                if(kind=="invite" && ValidId(Get("key")) && data.TryGetProperty("port",out var p) &&
                    p.ValueKind==JsonValueKind.Number && p.TryGetInt32(out int port) && port is >0 and <=65535)
                    link=$"http://{address}:{port}/{Get("key")}/";
                receive(other,who,room,kind,address,link);
            }
            catch(ObjectDisposedException){return;}
            catch(SocketException){if(!closed) await Task.Delay(250);}
            catch(Exception e) when (e is InvalidOperationException or JsonException) { }
        }
    }
    public void Dispose(){closed=true;udp.Dispose();}
}
