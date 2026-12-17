package com.magnifier;

import burp.api.montoya.BurpExtension;
import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import burp.api.montoya.persistence.PersistedObject;
import burp.api.montoya.proxy.http.InterceptedResponse;
import burp.api.montoya.proxy.http.ProxyResponseHandler;
import burp.api.montoya.proxy.http.ProxyResponseReceivedAction;
import burp.api.montoya.proxy.http.ProxyResponseToBeSentAction;
import com.magnifier.engine.PatternRegistry;
import com.magnifier.engine.ScanConfig;
import com.magnifier.export.CsvExporter;
import com.magnifier.export.ExcelExporter;
import com.magnifier.persist.MagnifierState;
import com.magnifier.persist.Store;
import com.magnifier.ui.MagnifierContextMenu;
import com.magnifier.ui.MagnifierTab;

import java.io.File;
import java.io.FileWriter;
import java.io.Writer;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Magnifier - Burp Suite extension that extracts sensitive information from marked
 * requests/responses, shows it in a per-category panel, persists it inside the Burp
 * project, and exports to Excel/CSV.
 */
public class MagnifierExtension implements BurpExtension {

    public static final String NAME = "Magnifier";

    private MontoyaApi api;
    private PersistedObject persisted;
    private PatternRegistry registry;
    private ScanConfig config;
    private AnalysisService service;
    private MagnifierTab tab;
    private ExecutorService executor;
    private ProgressCounter progress;

    @Override
    public void initialize(MontoyaApi api) {
        this.api = api;
        api.extension().setName(NAME);

        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "magnifier-scan");
            t.setDaemon(true);
            return t;
        });

        this.persisted = api.persistence().extensionData();
        MagnifierState state = Store.load(persisted);
        this.registry = new PatternRegistry(state.getPatterns());
        this.config = state.getConfig();
        this.service = new AnalysisService(registry, config);
        this.service.setFindings(state.getFindings());

        this.tab = new MagnifierTab(registry, config);
        tab.setOnExportExcel(this::exportExcel);
        tab.setOnExportCsv(this::exportCsv);
        tab.setOnClear(this::clearFindings);
        tab.setOnPatternsChanged(this::saveState);
        tab.setOnConfigChanged(this::saveState);
        tab.setScopeChecker(api.scope()::isInScope);
        tab.showFindings(service.getFindings());

        this.progress = new ProgressCounter(tab::setPending);

        api.userInterface().registerSuiteTab(NAME, tab.getComponent());
        api.userInterface().registerContextMenuItemsProvider(new MagnifierContextMenu(this::analyzeSelected));
        api.proxy().registerResponseHandler(new PassiveHandler());
        api.extension().registerUnloadingHandler(() -> {
            saveState();
            executor.shutdownNow();
        });

        api.logging().logToOutput("Magnifier loaded (" + registry.all().size()
                + " patterns, " + service.getFindings().size() + " findings restored)");
    }

    private void analyzeSelected(List<HttpRequestResponse> selected) {
        progress.add(selected.size());
        executor.submit(() -> {
            try {
                for (HttpRequestResponse rr : selected) {
                    try {
                        analyzeOne(rr);
                    } catch (RuntimeException e) {
                        api.logging().logToError("Magnifier analysis failed", e);
                    } finally {
                        progress.done();
                    }
                }
                saveState();
                tab.showFindings(service.getFindings());
            } catch (RuntimeException e) {
                api.logging().logToError("Magnifier analysis failed", e);
            }
        });
    }

    private void analyzeOne(HttpRequestResponse rr) {
        HttpRequest request = rr.request();
        HttpResponse response = rr.hasResponse() ? rr.response() : null;
        String reqText = request != null ? request.toString() : "";
        String respText = response != null ? response.toString() : "";
        String host = request != null && request.httpService() != null ? request.httpService().host() : "";
        String method = request != null ? request.method() : "";
        String url = request != null ? request.url() : "";
        service.analyze(reqText, respText, host, method, url);
    }

    private void clearFindings() {
        service.clear();
        saveState();
        tab.showFindings(service.getFindings());
    }

    private void exportExcel(File file) {
        executor.submit(() -> {
            try {
                ExcelExporter.export(service.getFindings(), file);
                api.logging().logToOutput("Magnifier exported " + file.getAbsolutePath());
            } catch (Exception e) {
                api.logging().logToError("Magnifier Excel export failed", e);
            }
        });
    }

    private void exportCsv(File file) {
        executor.submit(() -> {
            try (Writer w = new FileWriter(file)) {
                CsvExporter.export(service.getFindings(), w);
                api.logging().logToOutput("Magnifier exported " + file.getAbsolutePath());
            } catch (Exception e) {
                api.logging().logToError("Magnifier CSV export failed", e);
            }
        });
    }

    private synchronized void saveState() {
        MagnifierState state = new MagnifierState();
        state.setPatterns(registry.all());
        state.setFindings(service.getFindings());
        state.setConfig(config);
        Store.save(persisted, state);
    }

    /** Scans every proxied response when passive mode is enabled in the config. */
    private final class PassiveHandler implements ProxyResponseHandler {
        @Override
        public ProxyResponseReceivedAction handleResponseReceived(InterceptedResponse interceptedResponse) {
            if (config.isPassiveEnabled()) {
                final String respText = interceptedResponse.toString();
                final HttpRequest req = interceptedResponse.initiatingRequest();
                progress.add(1);
                executor.submit(() -> {
                    try {
                        String host = req != null && req.httpService() != null ? req.httpService().host() : "";
                        String method = req != null ? req.method() : "";
                        String url = req != null ? req.url() : "";
                        String reqText = req != null ? req.toString() : "";
                        service.analyze(reqText, respText, host, method, url);
                        saveState();
                        tab.showFindings(service.getFindings());
                    } catch (RuntimeException e) {
                        api.logging().logToError("Magnifier passive scan failed", e);
                    } finally {
                        progress.done();
                    }
                });
            }
            return ProxyResponseReceivedAction.continueWith(interceptedResponse);
        }

        @Override
        public ProxyResponseToBeSentAction handleResponseToBeSent(InterceptedResponse interceptedResponse) {
            return ProxyResponseToBeSentAction.continueWith(interceptedResponse);
        }
    }
}
