.PHONY: start stop restart build clean package

start:
	@echo "=== Start ==="
	@./start.sh

stop:
	@echo "=== Stop ==="
	@./stop.sh

restart: stop start

build:
	@echo "=== Building backend ==="
	mvn clean package -DskipTests -q
	@echo "=== Building frontend ==="
	cd dify-web && npm run build
	@echo "=== Build complete ==="

clean:
	@echo "=== Clean ==="
	mvn clean -q
	rm -rf dify-web/dist dify-web/node_modules/.vite
	rm -f backend.log frontend.log backend.pid frontend.pid
	@echo "=== Clean complete ==="

PACKAGE_NAME := dify-$(shell date +%Y%m%d%H%M%S)
PACKAGE_DIR := /tmp/$(PACKAGE_NAME)

package: build
	@echo "=== Packaging ==="
	mkdir -p $(PACKAGE_DIR)/backend $(PACKAGE_DIR)/frontend
	cp dify-app/target/dify-app-*.jar $(PACKAGE_DIR)/backend/
	cp -r dify-web/dist/* $(PACKAGE_DIR)/frontend/ 2>/dev/null || true
	cp start.sh stop.sh $(PACKAGE_DIR)/
	cd /tmp && tar czf $(PACKAGE_NAME).tar.gz $(PACKAGE_NAME)
	cp /tmp/$(PACKAGE_NAME).tar.gz .
	rm -rf $(PACKAGE_DIR)
	@echo "=== Package: $(PACKAGE_NAME).tar.gz ==="
