# ---- build ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY src ./src
RUN mkdir out && javac -encoding UTF-8 -d out $(find src -name "*.java")

# ---- runtime ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/out ./out
EXPOSE 5001
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-cp", "out", "br.com.finduhouse.email.Servidor"]
