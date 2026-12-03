// M wifi — Windows: who is on the router
// Designed by Mohamed Ibrahim © 2027
package main

import (
	"bufio"
	_ "embed"
	"encoding/binary"
	"encoding/json"
	"fmt"
	"net"
	"net/http"
	"os"
	"os/exec"
	"regexp"
	"runtime"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"
)

const (
	Version      = "1.0.2"
	UpdateRepo   = "pcpulse-app/pcpulse"
	UpdatePrefix = "mwifi-windows-v"
	UIPort       = 47855
)

//go:embed oui.dat
var ouiDat []byte

//go:embed page.html
var pageHTML []byte

// ---------------- OUI ----------------

var ouiPrefix []uint32
var ouiOff []uint32
var ouiBlob []byte

func loadOui() {
	n := binary.BigEndian.Uint32(ouiDat)
	ouiPrefix = make([]uint32, n)
	ouiOff = make([]uint32, n)
	p := 4
	for i := range ouiPrefix {
		ouiPrefix[i] = binary.BigEndian.Uint32(ouiDat[p:])
		p += 4
	}
	for i := range ouiOff {
		ouiOff[i] = binary.BigEndian.Uint32(ouiDat[p:])
		p += 4
	}
	ouiBlob = ouiDat[p:]
}

func vendorOf(mac string) string {
	parts := strings.Split(strings.ReplaceAll(mac, "-", ":"), ":")
	if len(parts) < 3 {
		return ""
	}
	var key uint32
	for i := 0; i < 3; i++ {
		v, err := strconv.ParseUint(parts[i], 16, 8)
		if err != nil {
			return ""
		}
		key = key<<8 | uint32(v)
	}
	lo, hi := 0, len(ouiPrefix)-1
	for lo <= hi {
		m := (lo + hi) / 2
		if ouiPrefix[m] == key {
			s := ouiOff[m]
			e := s
			for e < uint32(len(ouiBlob)) && ouiBlob[e] != 0 {
				e++
			}
			return string(ouiBlob[s:e])
		}
		if ouiPrefix[m] < key {
			lo = m + 1
		} else {
			hi = m - 1
		}
	}
	return ""
}

func locallyAdministered(mac string) bool {
	parts := strings.Split(strings.ReplaceAll(mac, "-", ":"), ":")
	v, err := strconv.ParseUint(parts[0], 16, 8)
	return err == nil && v&2 != 0
}

// ---------------- type guessing ----------------

const (
	catUnknown  = 0
	catPhone    = 1
	catComputer = 2
	catTV       = 3
	catIoT      = 4
	catRouter   = 5
)

func guessCat(vendor, host string) int {
	v := strings.ToLower(vendor)
	h := strings.ToLower(host)
	switch {
	case strings.Contains(h, "android"), strings.Contains(h, "iphone"), strings.Contains(h, "ipad"):
		return catPhone
	case strings.Contains(h, "macbook"), strings.HasPrefix(h, "imac"), strings.Contains(h, "mac-mini"),
		strings.Contains(h, "windows"), strings.Contains(h, "desktop-"), strings.Contains(h, "laptop-"):
		return catComputer
	case strings.Contains(v, "apple"):
		return catPhone
	case containsAny(v, "samsung", "xiaomi", "huawei", "oppo", "vivo", "realme", "oneplus", "honor",
		"infinix", "tecno", "itel", "motorola", "nokia", "google"):
		return catPhone
	case strings.Contains(v, "microsoft"):
		return catComputer
	case containsAny(v, "hp", "dell", "lenovo", "asus", "intel", "lite-on", "azurewave"):
		return catComputer
	case containsAny(v, "lg", "sony", "tcl"):
		return catTV
	case containsAny(v, "espressif", "tuya", "amazon"):
		return catIoT
	case containsAny(v, "tp-link", "d-link", "netgear", "raspberry"):
		return catRouter
	}
	return catUnknown
}

func containsAny(s string, subs ...string) bool {
	for _, x := range subs {
		if strings.Contains(s, x) {
			return true
		}
	}
	return false
}

func typeName(cat int, vendor, host string) string {
	v := strings.ToLower(vendor)
	h := strings.ToLower(host)
	switch cat {
	case catPhone:
		if strings.Contains(h, "iphone") || strings.Contains(h, "ipad") || strings.Contains(v, "apple") {
			return "iPhone / iPad"
		}
		if strings.Contains(h, "android") {
			return "Android phone"
		}
		return "Phone"
	case catComputer:
		if strings.Contains(v, "microsoft") || strings.Contains(h, "windows") || strings.Contains(h, "desktop-") {
			return "Windows PC"
		}
		if strings.Contains(h, "macbook") || strings.HasPrefix(h, "imac") {
			return "Mac"
		}
		return "Laptop / PC"
	case catTV:
		return "TV / display"
	case catIoT:
		return "Smart device"
	case catRouter:
		return "Network device"
	}
	return "Unknown"
}

// ---------------- scanning ----------------

type Dev struct {
	IP     string `json:"ip"`
	MAC    string `json:"mac"`
	Vendor string `json:"vendor"`
	Host   string `json:"host"`
	Model  string `json:"model"`
	Type   string `json:"type"`
	Cat    int    `json:"cat"`
	Self   bool   `json:"self"`
	Gate   bool   `json:"gate"`
}

type Own struct {
	IP     string `json:"ip"`
	Gate   string `json:"gate"`
	Signal int    `json:"signal"` // percent, -1 unknown
	Dist   int    `json:"dist"`   // meters, rough estimate, -1 unknown
	SSID   string `json:"ssid"`
}

type ScanState struct {
	mu    sync.Mutex
	Phase string `json:"phase"`
	Prog  float64 `json:"prog"`
	Done  bool   `json:"done"`
	Err   string `json:"err"`
	Devs  []Dev  `json:"devs"`
}

var scan ScanState

func (s *ScanState) set(phase string, prog float64) {
	s.mu.Lock()
	s.Phase, s.Prog = phase, prog
	s.mu.Unlock()
}

func ownIPv4() (net.IP, *net.IPNet, error) {
	ifaces, _ := net.Interfaces()
	for _, ifc := range ifaces {
		if ifc.Flags&net.FlagUp == 0 || ifc.Flags&net.FlagLoopback != 0 {
			continue
		}
		addrs, _ := ifc.Addrs()
		for _, a := range addrs {
			ip, ipnet, err := net.ParseCIDR(a.String())
			if err != nil {
				continue
			}
			if ip4 := ip.To4(); ip4 != nil && !ip4.IsLoopback() {
				return ip4, &net.IPNet{IP: ip4.Mask(ipnet.Mask), Mask: ipnet.Mask}, nil
			}
		}
	}
	return nil, nil, fmt.Errorf("no ipv4")
}

func subnetHosts(ip net.IP, ipnet *net.IPNet) []string {
	ones, bits := ipnet.Mask.Size()
	if bits-ones > 8 { // cap at /24 worth of hosts around own address
		base := append(net.IP(nil), ip...)
		base[3] = 0
		_, ipnet, _ = net.ParseCIDR(base.String() + "/24")
	}
	var out []string
	cur := append(net.IP(nil), ipnet.IP...)
	for i := 0; i < 1022; i++ {
		cur = addIP(cur, 1)
		if !ipnet.Contains(cur) {
			break
		}
		if !cur.Equal(ip) {
			out = append(out, cur.String())
		}
	}
	return out
}

func addIP(ip net.IP, n int) net.IP {
	v := binary.BigEndian.Uint32(ip.To4()) + uint32(n)
	b := make(net.IP, 4)
	binary.BigEndian.PutUint32(b, v)
	return b
}

func udpBlast(ips []string) {
	conn, err := net.ListenPacket("udp4", ":0")
	if err != nil {
		return
	}
	defer conn.Close()
	for _, s := range ips {
		addr, err := net.ResolveUDPAddr("udp4", s+":40009")
		if err != nil {
			continue
		}
		conn.WriteTo([]byte{1}, addr)
	}
}

var arpRe = regexp.MustCompile(`(?i)^\s*(\d{1,3}(?:\.\d{1,3}){3})\s+([0-9a-f]{2}[-:][0-9a-f]{2}[-:][0-9a-f]{2}[-:][0-9a-f]{2}[-:][0-9a-f]{2}[-:][0-9a-f]{2})\s`)

func readArp() map[string]string {
	out := map[string]string{}
	if runtime.GOOS != "windows" {
		if f, err := os.Open("/proc/net/arp"); err == nil {
			defer f.Close()
			sc := bufio.NewScanner(f)
			for sc.Scan() {
				f := strings.Fields(sc.Text())
				if len(f) >= 4 && f[2] == "0x2" && f[3] != "00:00:00:00:00:00" {
					out[f[0]] = strings.ToLower(f[3])
				}
			}
			return out
		}
	}
	cmd := exec.Command("arp", "-a")
	b, err := cmd.Output()
	if err != nil {
		return out
	}
	for _, ln := range strings.Split(string(b), "\n") {
		if m := arpRe.FindStringSubmatch(ln); m != nil {
			out[m[1]] = strings.ToLower(strings.ReplaceAll(m[2], "-", ":"))
		}
	}
	return out
}

var gwRe = regexp.MustCompile(`^\s*0\.0\.0\.0\s+0\.0\.0\.0\s+(\d{1,3}(?:\.\d{1,3}){3})\s`)

func defaultGateway(fallbackIP net.IP) string {
	if runtime.GOOS == "windows" {
		if b, err := exec.Command("route", "print", "-4").Output(); err == nil {
			for _, ln := range strings.Split(string(b), "\n") {
				if m := gwRe.FindStringSubmatch(ln); m != nil {
					return m[1]
				}
			}
		}
	}
	// fallback: x.x.x.1 of own subnet
	g := append(net.IP(nil), fallbackIP...)
	g[3] = 1
	return g.String()
}

// windows: netsh wlan show interfaces -> the only % in the output is signal strength
var pctRe = regexp.MustCompile(`(\d{1,3})\s*%`)
var ssidRe = regexp.MustCompile(`^\s*SSID\s*:\s*(.+)$`)

func ownWifi() (ssid string, pct int) {
	pct = -1
	if runtime.GOOS != "windows" {
		return "", -1
	}
	b, err := exec.Command("netsh", "wlan", "show", "interfaces").Output()
	if err != nil {
		return "", -1
	}
	for _, ln := range strings.Split(string(b), "\n") {
		if m := ssidRe.FindStringSubmatch(ln); m != nil && !strings.Contains(ln, "BSSID") {
			ssid = strings.TrimSpace(m[1])
		}
		if m := pctRe.FindStringSubmatch(ln); m != nil {
			pct, _ = strconv.Atoi(m[1])
		}
	}
	return ssid, pct
}

func ownInfo() *Own {
	ip, _, err := ownIPv4()
	if err != nil {
		return nil
	}
	o := &Own{IP: ip.String(), Gate: defaultGateway(ip), Signal: -1, Dist: -1}
	ssid, pct := ownWifi()
	o.SSID = ssid
	o.Signal = pct
	if pct >= 0 {
		dbm := float64(pct)/2.0 - 100.0
		d := 1.0
		if dbm < -35 {
			d = pow10((-40 - dbm) / 30)
		}
		if d > 60 {
			d = 60
		}
		o.Dist = int(d + 0.5)
	}
	return o
}

func pow10(x float64) float64 {
	r := 1.0
	for ; x > 0; x-- {
		r *= 10
	}
	for ; x < 0; x++ {
		r /= 10
	}
	return r
}

func runScan() {
	scan.mu.Lock()
	scan.Done, scan.Err, scan.Devs = false, "", nil
	scan.mu.Unlock()
	scan.set("Reading network settings…", 0.05)

	ip, ipnet, err := ownIPv4()
	if err != nil {
		scan.mu.Lock()
		scan.Err = "No network connection"
		scan.mu.Unlock()
		return
	}
	own := ip.String()
	gate := defaultGateway(ip)
	hosts := subnetHosts(ip, ipnet)
	scan.set("Calling every device…", 0.1)
	udpBlast(hosts)
	time.Sleep(900 * time.Millisecond)
	scan.set("Reading the network table…", 0.4)
	arp := readArp()
	if len(arp) < 2 {
		udpBlast(hosts)
		time.Sleep(900 * time.Millisecond)
		arp = readArp()
	}
	scan.set("Getting names and details…", 0.65)

	ips := make([]string, 0, len(arp)+1)
	for k := range arp {
		ips = append(ips, k)
	}
	found := false
	for _, s := range ips {
		if s == own {
			found = true
		}
	}
	if !found {
		ips = append(ips, own)
	}

	var wg sync.WaitGroup
	var mu sync.Mutex
	devs := make([]Dev, 0, len(ips))
	sem := make(chan struct{}, 16)
	for _, sip := range ips {
		wg.Add(1)
		sem <- struct{}{}
		go func(sip string) {
			defer wg.Done()
			defer func() { <-sem }()
			mac := arp[sip]
			d := Dev{IP: sip, MAC: mac}
			if names, err := net.LookupAddr(sip); err == nil && len(names) > 0 {
				h := strings.TrimSuffix(names[0], ".")
				if i := strings.Index(h, "."); i > 0 {
					h = h[:i]
				}
				d.Host = h
			}
			d.Model = modelOf(d.Host)
			d.Vendor = vendorOf(mac)
			if d.Vendor == "" && mac != "" && locallyAdministered(mac) {
				d.Vendor = "Private address"
			}
			if (d.Vendor == "" || d.Vendor == "Private address") && d.Model != "" {
				if i := strings.Index(d.Model, " "); i > 0 {
					d.Vendor = d.Model[:i]
				} else {
					d.Vendor = d.Model
				}
			}
			d.Self = sip == own
			d.Gate = sip == gate
			if d.Gate {
				d.Cat = catRouter
				d.Type = "Router"
			} else if d.Self {
				d.Type = "Your device"
				d.Cat = catComputer
			} else {
				d.Cat = guessCat(d.Vendor, d.Host)
				d.Type = typeName(d.Cat, d.Vendor, d.Host)
			}
			mu.Lock()
			devs = append(devs, d)
			mu.Unlock()
		}(sip)
	}
	wg.Wait()
	sort.Slice(devs, func(i, j int) bool {
		if devs[i].Gate != devs[j].Gate {
			return devs[i].Gate
		}
		if devs[i].Self != devs[j].Self {
			return devs[i].Self
		}
		return lastOctet(devs[i].IP) < lastOctet(devs[j].IP)
	})
	scan.mu.Lock()
	scan.Devs = devs
	scan.Done = true
	scan.mu.Unlock()
	scan.set("", 1)
}

func lastOctet(ip string) int {
	p := strings.Split(ip, ".")
	if len(p) != 4 {
		return 0
	}
	n, _ := strconv.Atoi(p[3])
	return n
}

// ---------------- update check ----------------

type UpdateInfo struct {
	New bool   `json:"new"`
	Ver string `json:"ver"`
	URL string `json:"url"`
}

func newer(a, b string) bool {
	pa, pb := strings.Split(a, "."), strings.Split(b, ".")
	for i := 0; i < 3; i++ {
		var x, y int
		if i < len(pa) {
			x, _ = strconv.Atoi(strings.TrimSpace(pa[i]))
		}
		if i < len(pb) {
			y, _ = strconv.Atoi(strings.TrimSpace(pb[i]))
		}
		if x != y {
			return x > y
		}
	}
	return false
}

func checkUpdate() *UpdateInfo {
	cl := &http.Client{Timeout: 8 * time.Second}
	req, _ := http.NewRequest("GET", "https://api.github.com/repos/"+UpdateRepo+"/releases?per_page=50", nil)
	req.Header.Set("User-Agent", "mwifi")
	resp, err := cl.Do(req)
	if err != nil {
		return &UpdateInfo{}
	}
	defer resp.Body.Close()
	var rels []struct {
		Tag    string `json:"tag_name"`
		Draft  bool   `json:"draft"`
		Assets []struct {
			Name string `json:"name"`
			URL  string `json:"browser_download_url"`
		} `json:"assets"`
	}
	if json.NewDecoder(resp.Body).Decode(&rels) != nil {
		return &UpdateInfo{}
	}
	best := ""
	url := ""
	for _, r := range rels {
		if r.Draft || !strings.HasPrefix(r.Tag, UpdatePrefix) {
			continue
		}
		ver := strings.TrimPrefix(r.Tag, UpdatePrefix)
		if best == "" || newer(ver, best) {
			for _, a := range r.Assets {
				if strings.HasSuffix(strings.ToLower(a.Name), ".zip") || strings.HasSuffix(strings.ToLower(a.Name), ".exe") {
					best, url = ver, a.URL
				}
			}
		}
	}
	if best != "" && newer(best, Version) {
		return &UpdateInfo{New: true, Ver: best, URL: url}
	}
	return &UpdateInfo{}
}

// ---------------- http ui ----------------

func uiMux() *http.ServeMux {
	mux := http.NewServeMux()
	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
		w.Write(pageHTML)
	})
	mux.HandleFunc("/api/own", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/json; charset=utf-8")
		if o := ownInfo(); o != nil {
			json.NewEncoder(w).Encode(o)
		} else {
			w.Write([]byte("null"))
		}
	})
	mux.HandleFunc("/api/scan", func(w http.ResponseWriter, r *http.Request) {
		go runScan()
		w.Write([]byte("ok"))
	})
	mux.HandleFunc("/api/status", func(w http.ResponseWriter, r *http.Request) {
		scan.mu.Lock()
		defer scan.mu.Unlock()
		w.Header().Set("Content-Type", "application/json; charset=utf-8")
		json.NewEncoder(w).Encode(scan)
	})
	mux.HandleFunc("/api/update", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/json; charset=utf-8")
		json.NewEncoder(w).Encode(checkUpdate())
	})
	return mux
}

func openBrowser(url string) {
	if runtime.GOOS == "windows" {
		exec.Command("rundll32", "url.dll,FileProtocolHandler", url).Start()
	} else {
		exec.Command("xdg-open", url).Start()
	}
}

func main() {
	loadOui()
	loadModels()
	go func() {
		time.Sleep(700 * time.Millisecond)
		openBrowser(fmt.Sprintf("http://127.0.0.1:%d/", UIPort))
	}()
	ui := &http.Server{Addr: fmt.Sprintf("127.0.0.1:%d", UIPort), Handler: uiMux()}
	if err := ui.ListenAndServe(); err != nil {
		fmt.Println(err)
	}
}
