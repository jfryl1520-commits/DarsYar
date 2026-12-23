using System;
using System.IO;
using System.IO.Compression;
using System.Drawing;
using System.Text;
using System.Linq;
using System.Windows.Forms;
using System.Reflection;
using System.Threading;
using System.Web.Script.Serialization;
using Microsoft.Web.WebView2.WinForms;
using Microsoft.Web.WebView2.Core;

[assembly: AssemblyTitle("درس‌یار")]
[assembly: AssemblyProduct("DarsYar Desktop")]
[assembly: AssemblyVersion("1.2.0.0")]

static class Program {
    public static string Root, Files;
    public static readonly string Cpu =
        System.Runtime.InteropServices.RuntimeInformation.ProcessArchitecture.ToString().ToLowerInvariant();
    public static bool Test;
    [System.Runtime.InteropServices.DllImport("user32.dll")]
    static extern bool SetProcessDpiAwarenessContext(IntPtr context);

    [STAThread]
    static int Main(string[] args) {
        Test = args.Contains("--self-test");
        Root = Test ? Path.Combine(Path.GetTempPath(), "DarsYar-test-" + Guid.NewGuid())
            : Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "DarsYar");
        Files = Path.Combine(Root, "app-1.2", Cpu);
        using (var mutex = new Mutex(true, Test ? Guid.NewGuid().ToString() : @"Local\DarsYar.Desktop", out created)) {
            if (!created) {
                MessageBox.Show("درس‌یار باز است. از نوار وظیفه به آن برگرد.", "درس‌یار");
                return 0;
            }
            try {
                try { SetProcessDpiAwarenessContext(new IntPtr(-4)); } catch (EntryPointNotFoundException) {}
                Application.EnableVisualStyles();
                Directory.CreateDirectory(Files);
                using (var zip = new ZipArchive(Assembly.GetExecutingAssembly().GetManifestResourceStream("desktop.zip"))) {
                    foreach (var item in zip.Entries) {
                        var dest = Path.Combine(Files, item.FullName);
                        Directory.CreateDirectory(Path.GetDirectoryName(dest));
                        if (item.Name.Length > 0) item.ExtractToFile(dest, true);
                    }
                }
                AppDomain.CurrentDomain.AssemblyResolve += (s,e) => {
                    string n = new AssemblyName(e.Name).Name;
                    if(n!="Microsoft.Web.WebView2.WinForms" && n!="Microsoft.Web.WebView2.Core") return null;
                    return Assembly.LoadFrom(Path.Combine(Files,n+".dll"));
                };
                Start();
                return Environment.ExitCode;
            } catch(Exception e) { Fail(e); return 1; }
        }
    }
    static bool created;
    [System.Runtime.CompilerServices.MethodImpl(System.Runtime.CompilerServices.MethodImplOptions.NoInlining)]
    static void Start() { Application.Run(new Desktop()); }
    public static void Fail(Exception ex) {
        Environment.ExitCode=1;
        if(Test) File.WriteAllText(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"desktop-test.txt"),ex.ToString());
        else MessageBox.Show("راه‌اندازی انجام نشد. نصب Microsoft Edge WebView2 Runtime را بررسی کن.\n"+ex.Message,"درس‌یار");
    }
}

class Desktop : Form {
    const string Home="https://darsyar.local/index.html";
    readonly WebView2 view = new WebView2();
    readonly JavaScriptSerializer json = new JavaScriptSerializer {MaxJsonLength=180*1024*1024};
    public Desktop() {
        Text = "درس‌یار  •  کتابخانه و مرور";
        Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
        Size = new Size(1280,850);
        MinimumSize = new Size(750,570);
        StartPosition = FormStartPosition.CenterScreen;
        if(!Program.Test) WindowState=FormWindowState.Maximized;
        else { ShowInTaskbar=false; Opacity=0; }
        BackColor=Color.AliceBlue;
        view.Dock=DockStyle.Fill;
        Controls.Add(view);
        Load += Open;
    }
    async void Open(object sender,EventArgs args) {
        try {
            var loader = Path.Combine(Program.Files, "native", Program.Cpu);
            if (!File.Exists(Path.Combine(loader, "WebView2Loader.dll")))
                throw new PlatformNotSupportedException("نسخهٔ سازگار با این سیستم را دانلود کنید. " + Program.Cpu);
            CoreWebView2Environment.SetLoaderDllFolderPath(loader);
            var env=await CoreWebView2Environment.CreateAsync(null,Path.Combine(Program.Root,"Browser"));
            await view.EnsureCoreWebView2Async(env);
            var core=view.CoreWebView2;
            core.Settings.AreDevToolsEnabled=false;
            core.Settings.AreDefaultContextMenusEnabled=false;
            core.Settings.IsStatusBarEnabled=false;
            core.SetVirtualHostNameToFolderMapping("darsyar.local",Path.Combine(Program.Files,"ui"),CoreWebView2HostResourceAccessKind.Deny);
            core.NavigationStarting+=(s,e)=>{if(e.Uri!=Home)e.Cancel=true;};
            core.NewWindowRequested+=(s,e)=>e.Handled=true;
            core.WebMessageReceived+=Message;
            if(Program.Test) {
                core.NavigationCompleted+=async(s,e)=>{
                    try {
                        if (!e.IsSuccess) throw new Exception(e.WebErrorStatus.ToString());
                        for(int i=0;i<100;i++){
                            if((await core.ExecuteScriptAsync("!!document.querySelector('#signup')"))=="true")break;
                            await System.Threading.Tasks.Task.Delay(100);
                        }
                        var ok=await core.ExecuteScriptAsync("!!document.querySelector('#signup') && [...document.images].every(x=>x.naturalWidth>0)");
                        if(ok!="true") throw new Exception("View test failed: "+await core.ExecuteScriptAsync("document.body.innerText"));
                        var test=new Envelope {manifest="{\"darsyar\":1,\"library\":[]}",assets=new[]{"data:image/png;base64,QUJD"}};
                        var zip=Path.Combine(Program.Root,"test.zip");
                        SaveArchive(zip,test);
                        var copy=ReadArchive(zip);
                        if(copy.manifest!=test.manifest || copy.assets[0]!="QUJD")throw new Exception("ZIP test failed");
                        File.WriteAllText(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"desktop-test.txt"),"OK "+Program.Cpu+" WebView2, assets, local data and ZIP");
                    } catch(Exception err){Program.Fail(err);}
                    Close();
                };
            }
            core.Navigate(Home);
        } catch(Exception err){Program.Fail(err);Close();}
    }
    public class Envelope {
        public string cmd { get; set; }
        public string manifest { get; set; }
        public string[] assets { get; set; }
    }
    static void Write(ZipArchive z,string name,byte[] buffer) {
        using(var stream=z.CreateEntry(name,CompressionLevel.Optimal).Open())stream.Write(buffer,0,buffer.Length);
    }
    static void SaveArchive(string path,Envelope msg) {
        var temp=path+"."+Guid.NewGuid()+".tmp";
        try {
            var bytes=Encoding.UTF8.GetBytes(msg.manifest);
            if(bytes.Length>33554432)throw new InvalidDataException();
            using(var z=ZipFile.Open(temp,ZipArchiveMode.Create)){
                Write(z,"library.json",bytes);
                int i=0;
                foreach(var asset in msg.assets)
                    Write(z,"asset-"+i++,Convert.FromBase64String(asset.Substring(asset.IndexOf(',')+1)));
            }
            if(File.Exists(path))File.Replace(temp,path,null);
            else File.Move(temp,path);
        } finally {if(File.Exists(temp))File.Delete(temp);}
    }
    static Envelope ReadArchive(string path) {
        using(var z=ZipFile.OpenRead(path)){
            if(z.Entries.Count<1 || z.Entries.Count>20001 || z.Entries[0].FullName!="library.json")throw new InvalidDataException();
            var data=new Envelope{cmd="import",assets=new string[z.Entries.Count-1]};
            long remaining=96L*1024*1024;
            int index=0;
            foreach(var entry in z.Entries) {
                if(index>0 && entry.FullName!="asset-"+(index-1))throw new InvalidDataException();
                if(entry.Length>remaining || (index==0 && entry.Length>33554432))throw new InvalidDataException();
                using(var input=entry.Open())
                using(var output=new MemoryStream()){
                    var buf=new byte[65536]; int count;
                    while((count=input.Read(buf,0,buf.Length))>0){
                        remaining-=count;
                        if(remaining<0)throw new InvalidDataException();
                        output.Write(buf,0,count);
                    }
                    if(index==0)data.manifest=Encoding.UTF8.GetString(output.ToArray());
                    else data.assets[index-1]=Convert.ToBase64String(output.ToArray());
                }
                index++;
            }
            return data;
        }
    }
    void Message(object sender,CoreWebView2WebMessageReceivedEventArgs e) {
        if(e.Source!=Home)return;
        var message=e.WebMessageAsJson;
        BeginInvoke(new Action(()=>HandleMessage(message)));
    }
    void HandleMessage(string message) {
        var core=view.CoreWebView2;
        try {
            var msg=json.Deserialize<Envelope>(message);
            if(msg.cmd=="save"){
                using(var dialog=new SaveFileDialog {Filter="DarsYar ZIP|*.zip",FileName="DarsYar-"+DateTime.Now.ToString("yyyy-MM-dd")+".zip"}){
                    if(dialog.ShowDialog(this)!=DialogResult.OK)return;
                    SaveArchive(dialog.FileName,msg);
                    core.PostWebMessageAsJson("{\"cmd\":\"saved\"}");
                }
            } else if(msg.cmd=="load"){
                using(var dialog=new OpenFileDialog{Filter="DarsYar ZIP|*.zip"}){
                    if(dialog.ShowDialog(this)==DialogResult.OK)core.PostWebMessageAsJson(json.Serialize(ReadArchive(dialog.FileName)));
                }
            } else if(msg.cmd=="print")core.ShowPrintUI();
        } catch(Exception){core.PostWebMessageAsJson("{\"cmd\":\"error\"}");}
    }
}
