# Makefile - Tugas Besar IF2010 Pemrograman Berorientasi Objek 2026 (Nangor Blast)

JAVAC = javac
JAVA  = java
SRC_DIR = src
BIN_DIR = bin
MAIN_CLASS = Main

# Pemisah classpath berbeda di Windows (;) dan Linux/macOS (:)
ifeq ($(OS),Windows_NT)
	SEP = ;
else
	SEP = :
endif

SOURCES := $(shell find $(SRC_DIR) -name "*.java")

.PHONY: all build compile run clean

all: build

build: compile

compile:
	@mkdir -p $(BIN_DIR)
	$(JAVAC) -cp "lib/*" -d $(BIN_DIR) $(SOURCES)
	@echo "Build selesai! File .class tersimpan di folder $(BIN_DIR)/"

run: build
	$(JAVA) -cp "$(BIN_DIR)$(SEP)lib/*" $(MAIN_CLASS)

clean:
	rm -rf $(BIN_DIR)
	find . -name "*.class" -delete
	@echo "Folder $(BIN_DIR)/ dan seluruh file .class berhasil dibersihkan."
