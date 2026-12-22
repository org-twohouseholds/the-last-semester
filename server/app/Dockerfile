FROM eclipse-temurin:25-jre
RUN useradd --system app
COPY build/install/app/lib/ /app/lib/
USER app
ENTRYPOINT ["java", "-cp", "/app/lib/*", \
"com.extracreditstudios.thelastsemester.server.Server"]
