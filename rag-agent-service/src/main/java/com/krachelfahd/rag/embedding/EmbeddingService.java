package com.krachelfahd.rag.embedding;

import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.*;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Service
public class EmbeddingService {
    public static final String MODEL_ID = "multilingual-e5-small-v1";
    private final String directory;
    private HuggingFaceTokenizer tokenizer;
    private OrtEnvironment environment;
    private OrtSession session;

    public EmbeddingService(@Value("${rag.embedding.directory}") String directory) {
        this.directory = directory;
    }

    public String queryVector(String text) { return vector("query: " + text); }
    public String passageVector(String text) { return vector("passage: " + text); }

    private synchronized String vector(String text) {
        initialize();
        try {
            var encoding = tokenizer.encode(text);
            long[] ids = encoding.getIds();
            long[] mask = encoding.getAttentionMask();
            int length = Math.min(ids.length, 512);
            ids = Arrays.copyOf(ids, length);
            mask = Arrays.copyOf(mask, length);
            long[] shape = {1, length};
            try (var idTensor = OnnxTensor.createTensor(environment, new long[][]{ids});
                 var maskTensor = OnnxTensor.createTensor(environment, new long[][]{mask});
                 var typeTensor = OnnxTensor.createTensor(environment, new long[][]{new long[length]})) {
                Map<String, OnnxTensor> inputs = new HashMap<>();
                inputs.put("input_ids", idTensor);
                inputs.put("attention_mask", maskTensor);
                if (session.getInputNames().contains("token_type_ids")) inputs.put("token_type_ids", typeTensor);
                try (var output = session.run(inputs)) {
                    float[][][] states = (float[][][]) output.get("last_hidden_state").orElseThrow().getValue();
                    double[] pooled = new double[states[0][0].length];
                    double count = 0;
                    for (int i = 0; i < length; i++) {
                        if (mask[i] == 0) continue;
                        count++;
                        for (int j = 0; j < pooled.length; j++) pooled[j] += states[0][i][j];
                    }
                    if (count == 0) throw new IllegalStateException("Aucun token");
                    double norm = 0;
                    for (int j = 0; j < pooled.length; j++) { pooled[j] /= count; norm += pooled[j] * pooled[j]; }
                    norm = Math.sqrt(norm);
                    if (norm == 0) throw new IllegalStateException("Vecteur nul");
                    StringJoiner result = new StringJoiner(",", "[", "]");
                    for (double value : pooled) result.add(Float.toString((float)(value / norm)));
                    return result.toString();
                }
            }
        } catch (OrtException e) {
            throw new IllegalStateException("Calcul de l'embedding impossible", e);
        }
    }

    private void initialize() {
        if (session != null) return;
        Path dir = Path.of(directory);
        if (!Files.isDirectory(dir)) dir = Path.of("..").resolve(directory).normalize();
        if (!Files.isRegularFile(dir.resolve("model.onnx")) || !Files.isRegularFile(dir.resolve("tokenizer.json")))
            throw new IllegalStateException("Modèle E5 absent. Exécute scripts/download-e5-model.ps1.");
        try {
            environment = OrtEnvironment.getEnvironment();
            tokenizer = HuggingFaceTokenizer.newInstance(dir.resolve("tokenizer.json"));
            try (var options = new OrtSession.SessionOptions()) {
                session = environment.createSession(dir.resolve("model.onnx").toString(), options);
            }
        } catch (Exception e) {
            if (tokenizer != null) { tokenizer.close(); tokenizer = null; }
            throw new IllegalStateException("Chargement du modèle E5 impossible", e);
        }
    }

    @PreDestroy
    public synchronized void close() {
        if (tokenizer != null) tokenizer.close();
        if (session != null) {
            try { session.close(); } catch (OrtException e) { throw new IllegalStateException(e); }
        }
    }
}
