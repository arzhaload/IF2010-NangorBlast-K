# Makefile - Tugas Besar IF2010 Pemrograman Berorientasi Objek 2026 (Nangor Blast)

JAVAC = javac
JAVA  = java
SRC_DIR = src
BIN_DIR = bin
MAIN_CLASS = Main

SOURCES := $(shell find $(SRC_DIR) -name "*.java")

.PHONY: all build compile run clean

all: build

build: compile

compile:
	@mkdir -p $(BIN_DIR)
	$(JAVAC) -d $(BIN_DIR) $(SOURCES)
	@echo "Build selesai! File .class tersimpan di folder $(BIN_DIR)/"

run: build
	$(JAVA) -cp $(BIN_DIR) $(MAIN_CLASS)

clean:
	rm -rf $(BIN_DIR)
	find . -name "*.class" -delete
	@echo "Folder $(BIN_DIR)/ dan seluruh file .class berhasil dibersihkan."
