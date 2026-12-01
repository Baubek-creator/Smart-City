package kz.shymkent.smartcity.opendata.presentation;

import org.springframework.security.access.prepost.PreAuthorize;

import kz.shymkent.smartcity.opendata.application.DatasetSummary;
import kz.shymkent.smartcity.opendata.application.GetDatasetContentUseCase;
import kz.shymkent.smartcity.opendata.application.GetOpenDataCatalogUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Mini-project #9 (Open Data Portal). Entirely public/permitAll -- that is the point of
 *  an open data portal -- and read-only; there is no write path here at all. */
@RestController
@RequestMapping("/api/opendata")
public class OpenDataController {

    private final GetOpenDataCatalogUseCase getOpenDataCatalogUseCase;
    private final GetDatasetContentUseCase getDatasetContentUseCase;

    public OpenDataController(GetOpenDataCatalogUseCase getOpenDataCatalogUseCase, GetDatasetContentUseCase getDatasetContentUseCase) {
        this.getOpenDataCatalogUseCase = getOpenDataCatalogUseCase;
        this.getDatasetContentUseCase = getDatasetContentUseCase;
    }

    @GetMapping("/datasets")
    @PreAuthorize("permitAll()")
    public List<DatasetSummary> datasets() {
        return getOpenDataCatalogUseCase.list();
    }

    @GetMapping("/datasets/{slug}")
    @PreAuthorize("permitAll()")
    public Object dataset(@PathVariable String slug) {
        return getDatasetContentUseCase.content(slug);
    }
}
