///
///
///

import { environment } from "src/environments/environment";

export default class EnvironmentUtil {

    static getApiUrl(): string {
        const context = environment.apiUrl;

        if (context == '.') {
            return "";
        }

        return context;
    }

}
