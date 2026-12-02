package main

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"image"
	"image/color"
	"image/draw"
	_ "image/gif"
	"image/jpeg"
	_ "image/png"
	"io"
	"net/http"
	"net/http/cookiejar"
	"net/url"
	"os"
	"path"
	"path/filepath"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"

	_ "golang.org/x/image/webp"
	"golang.org/x/net/html"
)

const userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

var jar, _ = cookiejar.New(nil)
var httpc = &http.Client{Timeout: 40 * time.Second, Jar: jar}

var LooseMode bool // keep images from all folders, not only the main group

var (
	ErrProtected = errors.New("blocked by the site's bot check")
	ErrLocked    = errors.New("locked chapter")
)

type Chapter struct {
	Title  string
	URL    string
	ID     string
	Local  string // saved .html file to read instead of downloading the page
	Num    float64
	HasNum bool
}

type Series struct {
	Name     string
	URL      string
	Kind     string // "generic" or "mangadex"
	Lang     string
	Chapters []*Chapter
}

func fetch(u, referer string, extra map[string]string) ([]byte, int, error) {
	req, err := http.NewRequest("GET", u, nil)
	if err != nil {
		return nil, 0, err
	}
	req.Header.Set("User-Agent", userAgent)
	req.Header.Set("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
	req.Header.Set("Accept-Language", "en-US,en;q=0.9")
	if referer != "" {
		req.Header.Set("Referer", referer)
	}
	for k, v := range extra {
		req.Header.Set(k, v)
	}
	resp, err := httpc.Do(req)
	if err != nil {
		return nil, 0, err
	}
	defer resp.Body.Close()
	b, err := io.ReadAll(io.LimitReader(resp.Body, 80<<20))
	return b, resp.StatusCode, err
}

func looksProtected(code int, body []byte) bool {
	s := strings.ToLower(string(body[:min(len(body), 6000)]))
	if strings.Contains(s, "just a moment") || strings.Contains(s, "cf-browser-verification") || strings.Contains(s, "challenge-platform") && strings.Contains(s, "cloudflare") || strings.Contains(s, "attention required") || strings.Contains(s, "g-recaptcha") && len(body) < 20000 {
		return true
	}
	return code == 403 || code == 503 && strings.Contains(s, "cloudflare")
}

// ---------------- chapter list ----------------

var chapWordRe = regexp.MustCompile(`(?i)(chapter|chap\.?|ch\.?|episode|ep\.?|cap[ií]tulo|الفصل|الحلقة|话|話|章)\s*[-#:_]?\s*(\d+(?:[.,]\d+)?)`)
var chapPathRe = regexp.MustCompile(`(?i)(chapter|chap|ch|episode|ep|capitulo|cap)[-_./ ]*(\d+)(?:[.-](\d{1,2}))?`)
var chapSegRe = regexp.MustCompile(`(?i)^(chapter|chap|ch|episode|ep|capitulo|cap)[-_.]?\d`)

type cand struct {
	title string
	href  string
	num   float64
	has   bool
	key   string
}

func attr(n *html.Node, k string) string {
	for _, a := range n.Attr {
		if a.Key == k {
			return a.Val
		}
	}
	return ""
}

func textOf(n *html.Node) string {
	var sb strings.Builder
	var f func(*html.Node)
	f = func(x *html.Node) {
		if x.Type == html.TextNode {
			sb.WriteString(x.Data)
		}
		for c := x.FirstChild; c != nil; c = c.NextSibling {
			f(c)
		}
	}
	f(n)
	return strings.Join(strings.Fields(sb.String()), " ")
}

func parseNum(s string) (float64, bool) {
	s = strings.Replace(s, ",", ".", 1)
	v, err := strconv.ParseFloat(s, 64)
	return v, err == nil
}

func seriesKey(p string) string {
	segs := strings.Split(strings.Trim(p, "/"), "/")
	for i, s := range segs {
		if chapSegRe.MatchString(s) {
			return "/" + strings.Join(segs[:i], "/")
		}
	}
	if len(segs) > 1 {
		return "/" + strings.Join(segs[:len(segs)-1], "/")
	}
	return "/"
}

func chapterCands(doc *html.Node, base *url.URL) []cand {
	var out []cand
	var walk func(*html.Node)
	walk = func(n *html.Node) {
		if n.Type == html.ElementNode {
			var href, title string
			if n.Data == "a" {
				href = attr(n, "href")
				title = textOf(n)
			} else if n.Data == "option" {
				href = attr(n, "value")
				title = textOf(n)
			}
			if href != "" && !strings.HasPrefix(href, "#") && !strings.HasPrefix(strings.ToLower(href), "javascript") {
				if u, err := base.Parse(href); err == nil && (u.Scheme == "http" || u.Scheme == "https") && u.Host == base.Host {
					u.Fragment = ""
					c := cand{title: title, href: u.String()}
					if m := chapWordRe.FindStringSubmatch(title); m != nil {
						c.num, c.has = parseNum(m[2])
					}
					pm := chapPathRe.FindStringSubmatch(u.Path)
					if !c.has && pm != nil {
						s := pm[2]
						if pm[3] != "" {
							s += "." + pm[3]
						}
						c.num, c.has = parseNum(s)
					}
					if c.has || pm != nil {
						c.key = seriesKey(u.Path)
						out = append(out, c)
					}
				}
			}
		}
		for c := n.FirstChild; c != nil; c = c.NextSibling {
			walk(c)
		}
	}
	walk(doc)
	return out
}

func buildChapters(cs []cand, selfURL string) []*Chapter {
	if len(cs) == 0 {
		return nil
	}
	groups := map[string]int{}
	for _, c := range cs {
		groups[c.key]++
	}
	best, bn := "", -1
	for _, c := range cs { // doc order tie-break
		if groups[c.key] > bn {
			best, bn = c.key, groups[c.key]
		}
	}
	seenURL := map[string]bool{}
	seenNum := map[float64]bool{}
	var list []*Chapter
	for _, c := range cs {
		if c.key != best || seenURL[c.href] {
			continue
		}
		seenURL[c.href] = true
		if c.has {
			if seenNum[c.num] {
				continue
			}
			seenNum[c.num] = true
		}
		t := c.title
		if len(t) > 80 {
			t = t[:80]
		}
		list = append(list, &Chapter{Title: t, URL: c.href, Num: c.num, HasNum: c.has})
	}
	// ascending by number; unnumbered ones first, in reverse document order
	var nonum, withnum []*Chapter
	for _, c := range list {
		if c.HasNum {
			withnum = append(withnum, c)
		} else {
			nonum = append([]*Chapter{c}, nonum...)
		}
	}
	sort.SliceStable(withnum, func(i, j int) bool { return withnum[i].Num < withnum[j].Num })
	return append(nonum, withnum...)
}

var nameJunk = regexp.MustCompile(`(?i)\s*(read|online|manga|manhwa|manhua|free|raw|scans?)\s*$`)

func cleanName(s string) string {
	s = strings.TrimSpace(html.UnescapeString(s))
	for _, sep := range []string{" | ", " - ", " – ", " — ", " :: ", " » "} {
		if i := strings.Index(s, sep); i > 2 {
			s = s[:i]
		}
	}
	s = regexp.MustCompile(`(?i)\s*(chapter|ch\.?|episode)\s*\d.*$`).ReplaceAllString(s, "")
	for i := 0; i < 3; i++ {
		s = nameJunk.ReplaceAllString(s, "")
	}
	s = sanitize(s)
	if s == "" {
		s = "Manga"
	}
	return s
}

func sanitize(s string) string {
	r := strings.NewReplacer("<", "", ">", "", ":", "", "\"", "", "/", "", "\\", "", "|", "", "?", "", "*", "", "\n", " ", "\r", "")
	s = strings.TrimSpace(r.Replace(s))
	s = strings.TrimRight(s, ". ")
	if len(s) > 100 {
		s = s[:100]
	}
	return s
}

func pageTitle(doc *html.Node) string {
	title, og, h1 := "", "", ""
	var walk func(*html.Node)
	walk = func(n *html.Node) {
		if n.Type == html.ElementNode {
			switch n.Data {
			case "title":
				if title == "" {
					title = textOf(n)
				}
			case "meta":
				if attr(n, "property") == "og:title" && og == "" {
					og = attr(n, "content")
				}
			case "h1":
				if h1 == "" {
					h1 = textOf(n)
				}
			}
		}
		for c := n.FirstChild; c != nil; c = c.NextSibling {
			walk(c)
		}
	}
	walk(doc)
	for _, s := range []string{og, title, h1} {
		if s != "" {
			return s
		}
	}
	return ""
}

func looksLikeChapterURL(u *url.URL) bool { return chapPathRe.MatchString(u.Path) }

func LoadSeries(raw, lang string) (*Series, error) {
	raw0 := raw
	raw = strings.TrimSpace(raw)
	if p := strings.Trim(raw0, "\" "); fileExists(p) {
		return loadLocal(p)
	}
	if !strings.HasPrefix(raw, "http") {
		raw = "https://" + raw
	}
	u, err := url.Parse(raw)
	if err != nil || u.Host == "" {
		return nil, errors.New("That does not look like a link")
	}
	if strings.Contains(u.Host, "mangadex.org") {
		return loadMangaDex(u, lang)
	}
	body, code, err := fetch(raw, u.Scheme+"://"+u.Host+"/", nil)
	if err != nil {
		return nil, fmt.Errorf("Could not open the page: %v", err)
	}
	if looksProtected(code, body) {
		return nil, ErrProtected
	}
	if code >= 400 {
		return nil, fmt.Errorf("The site answered with error %d", code)
	}
	doc, err := html.Parse(bytes.NewReader(body))
	if err != nil {
		return nil, err
	}
	s := &Series{URL: raw, Kind: "generic", Name: cleanName(pageTitle(doc))}
	chs := buildChapters(chapterCands(doc, u), raw)
	// Madara-style sites load the list with public ajax calls
	if len(chs) < 2 && strings.Contains(string(body), "wp-manga") {
		for _, l := range madaraLists(raw, u, string(body)) {
			if len(l) > len(chs) {
				chs = l
			}
		}
	}
	// an input that is itself a chapter page: look for the series page
	if len(chs) < 2 && looksLikeChapterURL(u) {
		segs := strings.Split(strings.Trim(u.Path, "/"), "/")
		for i := len(segs) - 1; i >= 1; i-- {
			pu := *u
			pu.Path = "/" + strings.Join(segs[:i], "/") + "/"
			pu.RawQuery = ""
			b, c, err := fetch(pu.String(), raw, nil)
			if err != nil || c >= 400 || looksProtected(c, b) {
				continue
			}
			d2, err := html.Parse(bytes.NewReader(b))
			if err != nil {
				continue
			}
			l := buildChapters(chapterCands(d2, &pu), pu.String())
			if len(l) < 2 && strings.Contains(string(b), "wp-manga") {
				for _, x := range madaraLists(pu.String(), &pu, string(b)) {
					if len(x) > len(l) {
						l = x
					}
				}
			}
			if len(l) >= 2 {
				chs = l
				s.URL = pu.String()
				s.Name = cleanName(pageTitle(d2))
				break
			}
		}
	}
	if len(chs) == 0 {
		chs = []*Chapter{{Title: "This page", URL: raw}}
	}
	s.Chapters = chs
	return s, nil
}

func fileExists(p string) bool {
	if len(p) < 3 {
		return false
	}
	st, err := os.Stat(p)
	return err == nil && !st.IsDir()
}

var canonRe = regexp.MustCompile(`(?i)<link[^>]+rel=["']canonical["'][^>]+href=["']([^"']+)["']|<meta[^>]+property=["']og:url["'][^>]+content=["']([^"']+)["']`)

func loadLocal(p string) (*Series, error) {
	b, err := os.ReadFile(p)
	if err != nil {
		return nil, err
	}
	doc, err := html.Parse(bytes.NewReader(b))
	if err != nil {
		return nil, err
	}
	base := ""
	if m := canonRe.FindStringSubmatch(string(b)); m != nil {
		base = m[1]
		if base == "" {
			base = m[2]
		}
	}
	if base == "" {
		return nil, errors.New("This saved page does not say which site it came from. Open it from the site and save it as \"Webpage, HTML only\", or paste the page link instead")
	}
	return &Series{URL: base, Kind: "generic", Name: cleanName(pageTitle(doc)), Chapters: []*Chapter{{Title: "Saved page: " + filepath.Base(p), URL: base, Local: p}}}, nil
}

var madaraIDRe = regexp.MustCompile(`data-id=["'](\d+)["']|"manga_id"\s*:\s*"?(\d+)|manga_id\s*=\s*"?(\d+)|data-post=["'](\d+)["']|postid-(\d+)`)

func madaraLists(raw string, u *url.URL, body string) [][]*Chapter {
	var out [][]*Chapter
	try := func(b []byte, c int, err error) {
		if err == nil && c < 400 {
			if d, err := html.Parse(bytes.NewReader(b)); err == nil {
				out = append(out, buildChapters(chapterCands(d, u), raw))
			}
		}
	}
	try(fetch2(strings.TrimRight(raw, "/")+"/ajax/chapters/", raw, "POST", ""))
	if m := madaraIDRe.FindStringSubmatch(body); m != nil {
		id := ""
		for _, g := range m[1:] {
			if g != "" {
				id = g
				break
			}
		}
		try(fetch2(u.Scheme+"://"+u.Host+"/wp-admin/admin-ajax.php", raw, "POST", "action=manga_get_chapters&manga="+id))
	}
	return out
}

func fetch2(u, referer, method, form string) ([]byte, int, error) {
	var rd io.Reader
	if form != "" {
		rd = strings.NewReader(form)
	}
	req, _ := http.NewRequest(method, u, rd)
	req.Header.Set("User-Agent", userAgent)
	req.Header.Set("Referer", referer)
	req.Header.Set("X-Requested-With", "XMLHttpRequest")
	if form != "" {
		req.Header.Set("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
	}
	resp, err := httpc.Do(req)
	if err != nil {
		return nil, 0, err
	}
	defer resp.Body.Close()
	b, err := io.ReadAll(io.LimitReader(resp.Body, 20<<20))
	return b, resp.StatusCode, err
}

// ---------------- MangaDex (public API) ----------------

var mdIDRe = regexp.MustCompile(`/(title|chapter)/([0-9a-fA-F-]{36})`)

func mdJSON(u string, v any) error {
	b, code, err := fetch(u, "", map[string]string{"Accept": "application/json"})
	if err != nil {
		return err
	}
	if code >= 400 {
		return fmt.Errorf("MangaDex answered with error %d", code)
	}
	return json.Unmarshal(b, v)
}

func loadMangaDex(u *url.URL, lang string) (*Series, error) {
	m := mdIDRe.FindStringSubmatch(u.Path)
	if m == nil {
		return nil, errors.New("Open a MangaDex title page (mangadex.org/title/...) and paste that link")
	}
	id := m[2]
	if m[1] == "chapter" {
		var c struct {
			Data struct {
				Relationships []struct{ ID, Type string } `json:"relationships"`
			} `json:"data"`
		}
		if err := mdJSON("https://api.mangadex.org/chapter/"+id, &c); err != nil {
			return nil, err
		}
		id = ""
		for _, r := range c.Data.Relationships {
			if r.Type == "manga" {
				id = r.ID
			}
		}
		if id == "" {
			return nil, errors.New("Could not find the series for that chapter")
		}
	}
	if lang == "" {
		lang = "en"
	}
	var info struct {
		Data struct {
			Attributes struct {
				Title map[string]string `json:"title"`
			} `json:"attributes"`
		} `json:"data"`
	}
	if err := mdJSON("https://api.mangadex.org/manga/"+id, &info); err != nil {
		return nil, err
	}
	name := info.Data.Attributes.Title["en"]
	if name == "" {
		for _, v := range info.Data.Attributes.Title {
			name = v
			break
		}
	}
	s := &Series{Name: cleanName(name), URL: "https://mangadex.org/title/" + id, Kind: "mangadex", Lang: lang}
	seen := map[string]bool{}
	for off := 0; off < 10000; off += 500 {
		var feed struct {
			Total int `json:"total"`
			Data  []struct {
				ID         string `json:"id"`
				Attributes struct {
					Chapter     string  `json:"chapter"`
					Title       string  `json:"title"`
					Pages       int     `json:"pages"`
					ExternalURL *string `json:"externalUrl"`
				} `json:"attributes"`
			} `json:"data"`
		}
		q := fmt.Sprintf("https://api.mangadex.org/manga/%s/feed?translatedLanguage[]=%s&order[chapter]=asc&limit=500&offset=%d&includeExternalUrl=0", id, url.QueryEscape(lang), off)
		if err := mdJSON(q, &feed); err != nil {
			return nil, err
		}
		for _, d := range feed.Data {
			a := d.Attributes
			if a.ExternalURL != nil || a.Pages == 0 {
				continue
			}
			c := &Chapter{ID: d.ID, Title: a.Title}
			if v, ok := parseNum(a.Chapter); ok {
				c.Num, c.HasNum = v, true
				key := a.Chapter
				if seen[key] {
					continue
				}
				seen[key] = true
			}
			s.Chapters = append(s.Chapters, c)
		}
		if off+500 >= feed.Total {
			break
		}
		time.Sleep(250 * time.Millisecond)
	}
	if len(s.Chapters) == 0 {
		return nil, fmt.Errorf("No readable chapters in language \"%s\" (external or empty chapters are skipped)", lang)
	}
	return s, nil
}

func mdImages(id string) ([]string, error) {
	var r struct {
		BaseURL string `json:"baseUrl"`
		Chapter struct {
			Hash string   `json:"hash"`
			Data []string `json:"data"`
		} `json:"chapter"`
	}
	if err := mdJSON("https://api.mangadex.org/at-home/server/"+id, &r); err != nil {
		return nil, err
	}
	var out []string
	for _, f := range r.Chapter.Data {
		out = append(out, r.BaseURL+"/data/"+r.Chapter.Hash+"/"+f)
	}
	return out, nil
}

// ---------------- chapter images ----------------

var badWords = []string{"logo", "icon", "avatar", "banner", "/ads/", "/ad/", "advert", "sprite", "emoji", "thumb", "favicon", "loading", "placeholder", "gravatar", "button", "pixel", "tracking", "blank", "spinner", "/themes/", "/plugins/", "discord", "facebook", "twitter", "patreon", "social", "badge", "cover-small", "profile", "doubleclick", "googlesyndication", "adsystem", "/wp-includes/", ".svg", ".gif", "1x1"}
var imgExtRe = regexp.MustCompile(`(?i)\.(jpe?g|png|webp|avif)(\?|$)`)
var scriptImgRe = regexp.MustCompile(`(?i)https?://[^"'\s\\<>()]+?\.(?:jpe?g|png|webp|avif)(?:\?[^"'\s\\<>()]*)?`)
var lockedRe = regexp.MustCompile(`(?i)(chapter is locked|locked chapter|unlock this chapter|premium chapter|coins? to (read|unlock)|log ?in to read|sign ?in to read|members only)`)

func okURL(u string) bool {
	l := strings.ToLower(u)
	for _, w := range badWords {
		if strings.Contains(l, w) {
			return false
		}
	}
	return true
}

func dirOf(u string) string {
	p, err := url.Parse(u)
	if err != nil {
		return u
	}
	return p.Host + path.Dir(p.Path)
}

func firstSrcset(s string) string {
	parts := strings.Split(s, ",")
	best := ""
	for _, p := range parts {
		f := strings.Fields(strings.TrimSpace(p))
		if len(f) > 0 {
			best = f[0]
		}
	}
	return best
}

func imgCands(doc *html.Node, base *url.URL) (dom []string, scripts []string) {
	add := func(list *[]string, raw string) {
		raw = strings.TrimSpace(raw)
		if raw == "" || strings.HasPrefix(raw, "data:") {
			return
		}
		u, err := base.Parse(raw)
		if err != nil {
			return
		}
		*list = append(*list, u.String())
	}
	var walk func(*html.Node)
	walk = func(n *html.Node) {
		if n.Type == html.ElementNode {
			switch n.Data {
			case "img":
				if w, err := strconv.Atoi(attr(n, "width")); err == nil && w > 0 && w < 200 {
					break
				}
				if h, err := strconv.Atoi(attr(n, "height")); err == nil && h > 0 && h < 100 {
					break
				}
				src := ""
				for _, k := range []string{"data-src", "data-lazy-src", "data-original", "data-cfsrc", "data-url", "data-lazy", "src"} {
					if v := strings.TrimSpace(attr(n, k)); v != "" && !strings.HasPrefix(v, "data:") {
						src = v
						break
					}
				}
				if src == "" {
					if ss := attr(n, "data-srcset"); ss != "" {
						src = firstSrcset(ss)
					} else if ss := attr(n, "srcset"); ss != "" {
						src = firstSrcset(ss)
					}
				}
				add(&dom, src)
			case "noscript":
				inner := textOf(n)
				if strings.Contains(inner, "<img") {
					if d2, err := html.Parse(strings.NewReader(inner)); err == nil {
						a, _ := imgCands(d2, base)
						dom = append(dom, a...)
					}
				}
				return
			case "script":
				t := strings.ReplaceAll(textOf(n), `\/`, `/`)
				t = strings.ReplaceAll(t, `\u002F`, `/`)
				for _, m := range scriptImgRe.FindAllString(t, -1) {
					add(&scripts, m)
				}
				return
			}
		}
		for c := n.FirstChild; c != nil; c = c.NextSibling {
			walk(c)
		}
	}
	walk(doc)
	return
}

func filterAll(list []string) []string {
	var out []string
	seen := map[string]bool{}
	for _, u := range list {
		if !seen[u] && okURL(u) && imgExtRe.MatchString(u) {
			seen[u] = true
			out = append(out, u)
		}
	}
	return out
}

func pickGroup(list []string) []string {
	var f []string
	seen := map[string]bool{}
	for _, u := range list {
		if seen[u] || !okURL(u) || !imgExtRe.MatchString(u) {
			continue
		}
		seen[u] = true
		f = append(f, u)
	}
	if len(f) == 0 {
		return nil
	}
	cnt := map[string]int{}
	for _, u := range f {
		cnt[dirOf(u)]++
	}
	best, bn := "", 0
	for _, u := range f {
		if cnt[dirOf(u)] > bn {
			best, bn = dirOf(u), cnt[dirOf(u)]
		}
	}
	var out []string
	for _, u := range f {
		if dirOf(u) == best {
			out = append(out, u)
		}
	}
	return out
}

// ChapterImages returns page image URLs in reading order.
func ChapterImages(s *Series, ch *Chapter) ([]string, error) {
	if s.Kind == "mangadex" {
		return mdImages(ch.ID)
	}
	var body []byte
	if ch.Local != "" {
		var err error
		if body, err = os.ReadFile(ch.Local); err != nil {
			return nil, err
		}
	} else {
		b, code, err := fetch(ch.URL, s.URL, nil)
		if err != nil {
			return nil, err
		}
		if looksProtected(code, b) {
			return nil, ErrProtected
		}
		if code >= 400 {
			return nil, fmt.Errorf("error %d", code)
		}
		body = b
	}
	doc, err := html.Parse(bytes.NewReader(body))
	if err != nil {
		return nil, err
	}
	base, _ := url.Parse(ch.URL)
	dom, scripts := imgCands(doc, base)
	g := pickGroup(dom)
	if LooseMode {
		g = filterAll(dom)
	}
	if len(g) < 3 {
		if g2 := pickGroup(scripts); len(g2) > len(g) {
			g = g2
		}
	}
	if len(g) == 0 {
		if lockedRe.MatchString(string(body)) {
			return nil, ErrLocked
		}
		return nil, errors.New("no page images found (the site may load pages in a way M Manga cannot read)")
	}
	return g, nil
}

type page struct {
	data []byte
	ext  string
	w, h int
}

func sniff(b []byte) string {
	switch {
	case len(b) > 3 && b[0] == 0xFF && b[1] == 0xD8:
		return "jpg"
	case len(b) > 8 && string(b[1:4]) == "PNG":
		return "png"
	case len(b) > 12 && string(b[0:4]) == "RIFF" && string(b[8:12]) == "WEBP":
		return "webp"
	case len(b) > 4 && string(b[0:3]) == "GIF":
		return "gif"
	case len(b) > 12 && string(b[4:8]) == "ftyp":
		return "avif"
	}
	return ""
}

func downloadImage(u, referer string) (*page, error) {
	var last error
	for try := 0; try < 3; try++ {
		if try > 0 {
			time.Sleep(time.Duration(try) * 800 * time.Millisecond)
		}
		b, code, err := fetch(u, referer, map[string]string{"Accept": "image/avif,image/webp,image/apng,image/*,*/*;q=0.8"})
		if err != nil {
			last = err
			continue
		}
		if code >= 400 {
			last = fmt.Errorf("error %d", code)
			if code == 403 || code == 404 {
				break
			}
			continue
		}
		ext := sniff(b)
		if ext == "" {
			last = errors.New("not an image")
			break
		}
		p := &page{data: b, ext: ext}
		if ext != "avif" {
			cfg, _, err := image.DecodeConfig(bytes.NewReader(b))
			if err != nil {
				last = err
				break
			}
			p.w, p.h = cfg.Width, cfg.Height
		}
		return p, nil
	}
	return nil, last
}

// plausible page: filters out small ads, icons and thumbnails after download
func plausible(p *page) bool {
	if p.ext == "avif" {
		return len(p.data) > 30000
	}
	if p.w < 300 && p.h < 300 {
		return false
	}
	mn := p.w
	if p.h < mn {
		mn = p.h
	}
	if mn < 150 {
		return false
	}
	if len(p.data) < 8000 {
		return false
	}
	return true
}

type Progress func(done, total int)

// DownloadChapter saves page images into dir. Returns file paths and how many failed.
func DownloadChapter(urls []string, referer, dir string, stop func() bool, prog Progress) ([]string, int, error) {
	if err := os.MkdirAll(dir, 0755); err != nil {
		return nil, 0, err
	}
	res := make([]*page, len(urls))
	var wg sync.WaitGroup
	var mu sync.Mutex
	done := 0
	sem := make(chan struct{}, 4)
	for i, u := range urls {
		if stop() {
			break
		}
		wg.Add(1)
		sem <- struct{}{}
		go func(i int, u string) {
			defer wg.Done()
			defer func() { <-sem }()
			p, err := downloadImage(u, referer)
			mu.Lock()
			if err == nil {
				res[i] = p
			}
			done++
			d := done
			mu.Unlock()
			prog(d, len(urls))
		}(i, u)
	}
	wg.Wait()
	if stop() {
		return nil, 0, errors.New("stopped")
	}
	var files []string
	failed := 0
	n := 0
	for _, p := range res {
		if p == nil {
			failed++
			continue
		}
		if !plausible(p) {
			continue
		}
		n++
		f := filepath.Join(dir, fmt.Sprintf("%03d.%s", n, p.ext))
		if err := os.WriteFile(f, p.data, 0644); err != nil {
			return nil, 0, err
		}
		files = append(files, f)
	}
	if n == 0 {
		return nil, failed, errors.New("no usable pages")
	}
	return files, failed, nil
}

// ---------------- PDF ----------------

func MakePDF(files []string, out string) error {
	type pg struct {
		jpg  []byte
		w, h int
		gray bool
	}
	var pages []pg
	for _, f := range files {
		b, err := os.ReadFile(f)
		if err != nil {
			return err
		}
		cfg, _, err := image.DecodeConfig(bytes.NewReader(b))
		isJPEG := sniff(b) == "jpg"
		gray := false
		if err == nil && isJPEG {
			switch cfg.ColorModel {
			case color.GrayModel:
				gray = true
			case color.YCbCrModel:
			default:
				isJPEG = false
			}
		}
		if err != nil || !isJPEG {
			im, _, err2 := image.Decode(bytes.NewReader(b))
			if err2 != nil {
				continue // skip formats we cannot decode (e.g. avif)
			}
			rgba := image.NewRGBA(im.Bounds())
			draw.Draw(rgba, rgba.Bounds(), image.NewUniform(color.White), image.Point{}, draw.Src)
			draw.Draw(rgba, rgba.Bounds(), im, im.Bounds().Min, draw.Over)
			var buf bytes.Buffer
			if err := jpeg.Encode(&buf, rgba, &jpeg.Options{Quality: 90}); err != nil {
				continue
			}
			b = buf.Bytes()
			cfg.Width, cfg.Height = rgba.Bounds().Dx(), rgba.Bounds().Dy()
			gray = false
		}
		pages = append(pages, pg{b, cfg.Width, cfg.Height, gray})
	}
	if len(pages) == 0 {
		return errors.New("no pages for pdf")
	}
	var buf bytes.Buffer
	offs := []int{}
	obj := func(s string) {
		offs = append(offs, buf.Len())
		buf.WriteString(s)
	}
	buf.WriteString("%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
	// object numbers: 1 catalog, 2 pages, then 3 per page
	obj("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
	var kids []string
	for i := range pages {
		kids = append(kids, fmt.Sprintf("%d 0 R", 3+i*3+2))
	}
	obj(fmt.Sprintf("2 0 obj\n<< /Type /Pages /Kids [%s] /Count %d >>\nendobj\n", strings.Join(kids, " "), len(pages)))
	for i, p := range pages {
		w, h := float64(p.w)*0.75, float64(p.h)*0.75
		if m := max(w, h); m > 14000 {
			k := 14000 / m
			w, h = w*k, h*k
		}
		cs := "/DeviceRGB"
		if p.gray {
			cs = "/DeviceGray"
		}
		n := 3 + i*3
		offs = append(offs, buf.Len())
		fmt.Fprintf(&buf, "%d 0 obj\n<< /Type /XObject /Subtype /Image /Width %d /Height %d /ColorSpace %s /BitsPerComponent 8 /Filter /DCTDecode /Length %d >>\nstream\n", n, p.w, p.h, cs, len(p.jpg))
		buf.Write(p.jpg)
		buf.WriteString("\nendstream\nendobj\n")
		content := fmt.Sprintf("q %.2f 0 0 %.2f 0 0 cm /Im0 Do Q", w, h)
		obj(fmt.Sprintf("%d 0 obj\n<< /Length %d >>\nstream\n%s\nendstream\nendobj\n", n+1, len(content), content))
		obj(fmt.Sprintf("%d 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.2f %.2f] /Resources << /XObject << /Im0 %d 0 R >> >> /Contents %d 0 R >>\nendobj\n", n+2, w, h, n, n+1))
	}
	xref := buf.Len()
	fmt.Fprintf(&buf, "xref\n0 %d\n0000000000 65535 f \n", len(offs)+1)
	for _, o := range offs {
		fmt.Fprintf(&buf, "%010d 00000 n \n", o)
	}
	fmt.Fprintf(&buf, "trailer\n<< /Size %d /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n", len(offs)+1, xref)
	return os.WriteFile(out, buf.Bytes(), 0644)
}

func chapterFolderName(c *Chapter, idx int) string {
	if c.HasNum {
		ip := int(c.Num)
		s := fmt.Sprintf("%03d", ip)
		if frac := c.Num - float64(ip); frac > 0.001 {
			s += strings.TrimPrefix(strconv.FormatFloat(frac, 'f', 2, 64), "0")
			s = strings.TrimRight(s, "0")
		}
		return "Chapter " + s
	}
	return fmt.Sprintf("Chapter %03d (%d)", idx, idx)
}
