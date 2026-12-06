FROM eclipse-temurin:25-jdk AS builder

WORKDIR /build

COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY crm-core-common/pom.xml crm-core-common/pom.xml
COPY crm-core-system-api/pom.xml crm-core-system-api/pom.xml
COPY crm-core-system/pom.xml crm-core-system/pom.xml
COPY crm-core-infra-api/pom.xml crm-core-infra-api/pom.xml
COPY crm-core-infra/pom.xml crm-core-infra/pom.xml
COPY crm-core-customer-api/pom.xml crm-core-customer-api/pom.xml
COPY crm-core-customer/pom.xml crm-core-customer/pom.xml
COPY crm-core-activity-api/pom.xml crm-core-activity-api/pom.xml
COPY crm-core-activity/pom.xml crm-core-activity/pom.xml
COPY crm-core-product-api/pom.xml crm-core-product-api/pom.xml
COPY crm-core-product/pom.xml crm-core-product/pom.xml
COPY crm-core-lead-api/pom.xml crm-core-lead-api/pom.xml
COPY crm-core-lead/pom.xml crm-core-lead/pom.xml
COPY crm-core-inquiry-api/pom.xml crm-core-inquiry-api/pom.xml
COPY crm-core-inquiry/pom.xml crm-core-inquiry/pom.xml
COPY crm-core-opportunity-api/pom.xml crm-core-opportunity-api/pom.xml
COPY crm-core-opportunity/pom.xml crm-core-opportunity/pom.xml
COPY crm-core-quotation-api/pom.xml crm-core-quotation-api/pom.xml
COPY crm-core-quotation/pom.xml crm-core-quotation/pom.xml
COPY crm-core-order-api/pom.xml crm-core-order-api/pom.xml
COPY crm-core-order/pom.xml crm-core-order/pom.xml
COPY crm-core-receipt-api/pom.xml crm-core-receipt-api/pom.xml
COPY crm-core-receipt/pom.xml crm-core-receipt/pom.xml
COPY crm-core-statistics/pom.xml crm-core-statistics/pom.xml
COPY crm-core-mail/pom.xml crm-core-mail/pom.xml
COPY crm-core-composition/pom.xml crm-core-composition/pom.xml
COPY crm-core-server/pom.xml crm-core-server/pom.xml

RUN chmod +x mvnw && ./mvnw --batch-mode --no-transfer-progress dependency:go-offline || true

COPY . .

RUN ./mvnw --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:25-jre

RUN groupadd --gid 1001 crm \
    && useradd --uid 1001 --gid 1001 --create-home crm \
    && mkdir -p /data/crm-files \
    && chown -R crm:crm /data/crm-files

WORKDIR /app

COPY --from=builder /build/crm-core-server/target/crm-core-server-*.jar /app/app.jar
RUN chown -R crm:crm /app

USER crm

EXPOSE 8080

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
