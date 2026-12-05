package main

import (
	"os"
	"time"
)

func main() {
	if len(os.Args) > 1 && os.Args[1] == "--after-update" {
		time.Sleep(1500 * time.Millisecond)
		if exe, err := os.Executable(); err == nil {
			go func() {
				for i := 0; i < 20; i++ {
					if os.Remove(exe+".old") == nil {
						return
					}
					if _, err := os.Stat(exe + ".old"); err != nil {
						return
					}
					time.Sleep(time.Second)
				}
			}()
		}
	}
	if !singleInstance() {
		return
	}
	loadConfig()
	registerF9(hotkeyCh)
	runUI()
}
