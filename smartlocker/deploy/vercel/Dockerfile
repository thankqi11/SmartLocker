FROM tomcat:10.1-jre21-temurin@sha256:6a434554c0407a133e7a8be5eb422e996d602550a64aaa4c0ed1e3949cda1c59
ENV CATALINA_BASE=/tmp/sl-tomcat SMARTLOCKER_PUSH_DIR=/tmp/sl-push \
    JAVA_OPTS="-Xms96m -Xmx640m -XX:TieredStopAtLevel=1 -Djava.security.egd=file:/dev/./urandom" \
    SMARTLOCKER_SEED_DEMO=true SMARTLOCKER_PAYMENT_MODE=demo
COPY smartlocker.war /opt/smartlocker.war
RUN sed -i 's/port="8080" protocol="HTTP\/1.1"/port="80" protocol="HTTP\/1.1" scheme="https" secure="true" proxyPort="443"/; s/autoDeploy="true"/autoDeploy="false"/' conf/server.xml
EXPOSE 80
RUN printf '%s' '<!DOCTYPE html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>SmartLocker</title><main style="max-width:34rem;margin:16vh auto;padding:2rem;font-family:system-ui;color:#172554"><h1>SmartLocker</h1><p>Ứng dụng đang chờ kết nối cơ sở dữ liệu. Vui lòng quay lại sau.</p></main></html>' > /opt/wait.html
CMD ["sh", "-ec", "mkdir -p $CATALINA_BASE/webapps/ROOT $CATALINA_BASE/logs $CATALINA_BASE/work $CATALINA_BASE/temp; cp -R $CATALINA_HOME/conf $CATALINA_BASE/; if [ -n \"$DATABASE_URL\" ]; then ln -sf /opt/smartlocker.war $CATALINA_BASE/webapps/smartlocker.war; echo '<% response.setStatus(302); response.setHeader(\"Location\", \"/smartlocker/\"); %>' > $CATALINA_BASE/webapps/ROOT/index.jsp; else cp /opt/wait.html $CATALINA_BASE/webapps/ROOT/index.html; fi; exec catalina.sh run"]
